/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystem.radar.project.service;

import com.ecosystem.radar.organization.entity.OrganizationEntity;
import com.ecosystem.radar.organization.repository.OrganizationRepository;
import com.ecosystem.radar.project.config.ProjectsProperties;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.mapper.ProjectMapper;
import com.ecosystem.radar.project.model.AttachLocalProjectRequest;
import com.ecosystem.radar.project.model.AttachRemoteGitProjectRequest;
import com.ecosystem.radar.project.model.CreateLocalProjectRequest;
import com.ecosystem.radar.project.model.CreateRequest;
import com.ecosystem.radar.project.model.Project;
import com.ecosystem.radar.project.model.UpdateRequest;
import com.ecosystem.radar.project.repository.ProjectRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectService {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._ -]+");

    private final ProjectRepository repository;
    private final ProjectIntegrationRepository integrationRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final ProjectsProperties properties;
    private final ProjectMapper mapper;

    @Transactional(readOnly = true)
    public List<Project> findAll() {
        return repository.findAll().stream().map(this::withStats).toList();
    }

    @Transactional(readOnly = true)
    public List<Project> findAllForOrganization(UUID organizationId) {
        List<Project> projects = new java.util.ArrayList<>();
        repository.findByName("radar-project").map(this::withStats).ifPresent(projects::add);
        repository.findByOrganization_Id(organizationId).stream().map(this::withStats).forEach(projects::add);
        return projects;
    }

    @Transactional(readOnly = true)
    public Project findById(UUID id) {
        return withStats(findEntity(id));
    }

    public Project create(CreateRequest request) {
        Project project = mapper.fromCreateRequestToModel(request);
        ProjectEntity entity = mapper.fromModelToEntity(project);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public Project createLocal(CreateLocalProjectRequest request, UUID organizationId) {
        if ("radar-project".equals(request.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The radar-project is built in and cannot be attached");
        }
        if (!"local_simlink".equals(request.getIntegrationType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported integration type");
        }
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isBlank() || !NAME.matcher(name).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project name");
        }
        Path source = attachedPath(request.getFolderPath());
        Path projectsRoot = Path.of(properties.getDirectory()).toAbsolutePath().normalize();
        Path link = projectsRoot.resolve(name).normalize();
        if (!projectsRoot.equals(link.getParent()) || Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Project folder already exists");
        }
        try {
            Files.createDirectories(projectsRoot);
            Files.createSymbolicLink(link, source);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot create project symlink", e);
        }
        try {
            Project project = mapper.fromCreateLocalRequestToModel(request);
            ProjectEntity entity = mapper.fromModelToEntity(project);
            entity.setOrganization(findOrganization(organizationId));
            entity = repository.save(entity);

            JsonNode parameters = JsonNodeFactory.instance.objectNode()
                    .put("path", source.toString())
                    .put("link", link.toString());
            ProjectIntegrationEntity integration = new ProjectIntegrationEntity();
            integration.setName(name);
            integration.setType(request.getIntegrationType());
            integration.setIntegrationParameters(parameters);
            integration.setProject(entity);
            integrationRepository.save(integration);
            return withStats(entity);
        } catch (RuntimeException e) {
            try {
                Files.deleteIfExists(link);
            } catch (IOException ignored) {
                // Keep the original failure.
            }
            throw e;
        }
    }

    public Project attachLocal(AttachLocalProjectRequest request, UUID organizationId, UUID userId) {
        if ("radar-project".equals(request.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The radar-project is built in and cannot be attached");
        }
        if (!"local_simlink".equals(request.getIntegrationType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported integration type");
        }
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isBlank() || !NAME.matcher(name).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project name");
        }
        Path source = attachedPath(request.getFolderPath());
        Path projectsRoot = Path.of(properties.getDirectory()).toAbsolutePath().normalize();
        Path link = projectsRoot.resolve(name).normalize();
        if (!projectsRoot.equals(link.getParent()) || !Files.isSymbolicLink(link)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project symlink was not created");
        }
        try {
            Path target = Files.readSymbolicLink(link).toAbsolutePath().normalize();
            if (!target.equals(source)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Project symlink points to a different folder");
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot read project symlink", e);
        }
        ProjectEntity entity = repository.findByOrganization_IdAndName(organizationId, name).orElse(null);
        if (entity == null) {
            Project project = mapper.fromAttachLocalRequestToModel(request);
            entity = mapper.fromModelToEntity(project);
        }
        entity.setName(name);
        entity.setOrganization(findOrganization(organizationId));
        entity = repository.save(entity);

        JsonNode parameters = JsonNodeFactory.instance.objectNode()
                .put("path", source.toString())
                .put("link", link.toString());
        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(entity.getId())
                .orElseGet(ProjectIntegrationEntity::new);
        integration.setName(name);
        integration.setType(request.getIntegrationType());
        integration.setIntegrationParameters(parameters);
        integration.setProject(entity);
        integrationRepository.save(integration);
        UserEntity user = userRepository.findById(userId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required"));
        if (user.getDefaultProject() == null || user.getDefaultProject().isBlank()) {
            user.setDefaultProject(name);
            userRepository.save(user);
        }
        return withStats(entity);
    }

    public Project attachRemoteGitProject(AttachRemoteGitProjectRequest request, UUID organizationId, UUID userId) {
        if ("radar-project".equals(request.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The radar-project is built in and cannot be attached");
        }
        if (!"git".equals(request.getIntegrationType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported integration type");
        }
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isBlank() || !NAME.matcher(name).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project name");
        }
        String externalId = request.getId() == null ? "" : request.getId().trim();
        if (externalId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project id is required");
        }

        ProjectEntity entity = repository.findByOrganization_IdAndName(organizationId, name).orElse(null);
        if (entity == null) {
            entity = new ProjectEntity();
            entity.setName(name);
            entity.setOrganization(findOrganization(organizationId));
            entity = repository.save(entity);
        }

        ProjectIntegrationEntity integration = integrationRepository.findByProject_Id(entity.getId())
                .orElseGet(ProjectIntegrationEntity::new);
        if (integration.getId() != null && !"git".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A local project is already attached");
        }
        JsonNode existingId = integration.getIntegrationParameters() == null
                ? null : integration.getIntegrationParameters().get("id");
        if (existingId != null && existingId.isTextual()
                && !externalId.equals(existingId.asText())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Project id does not match the attached project");
        }
        UUID currentProjectId = entity.getId();
        boolean usedByAnotherProject = integrationRepository.findAll().stream()
                .filter(item -> item.getProject() != null && !currentProjectId.equals(item.getProject().getId()))
                .map(ProjectIntegrationEntity::getIntegrationParameters)
                .filter(parameters -> parameters != null && parameters.hasNonNull("id"))
                .anyMatch(parameters -> externalId.equals(parameters.get("id").asText()));
        if (usedByAnotherProject) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Project id is already attached");
        }

        JsonNode parameters = JsonNodeFactory.instance.objectNode()
                .put("id", externalId)
                .put("config", "radar-config.yaml");
        integration.setName(name);
        integration.setType(request.getIntegrationType());
        integration.setIntegrationParameters(parameters);
        integration.setProject(entity);
        integrationRepository.save(integration);

        UserEntity user = userRepository.findById(userId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required"));
        if (user.getDefaultProject() == null || user.getDefaultProject().isBlank()) {
            user.setDefaultProject(name);
            userRepository.save(user);
        }
        return withStats(entity);
    }

    public void detachByName(String name, UUID organizationId, UUID userId) {
        if ("radar-project".equals(name)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The radar-project is built in and cannot be detached");
        }
        ProjectEntity entity = repository.findByOrganization_IdAndName(organizationId, name)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
        userRepository.findById(userId).ifPresent(user -> {
            if (name.equals(user.getDefaultProject())) {
                user.setDefaultProject(null);
                userRepository.save(user);
            }
        });
        delete(entity.getId());
    }

    public Project update(UUID id, UpdateRequest request) {
        ProjectEntity entity = findEntity(id);
        Project incoming = mapper.fromUpdateRequestToModel(request);
        mapper.updateEntityFromModel(incoming, entity);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public void delete(UUID id) {
        ProjectEntity entity = findEntity(id);
        if ("radar-project".equals(entity.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The radar-project is built in and cannot be deleted");
        }
        integrationRepository.findByProject_Id(id).ifPresent(integration -> {
            JsonNode linkNode = integration.getIntegrationParameters() == null
                    ? null : integration.getIntegrationParameters().get("link");
            if (linkNode != null && linkNode.isTextual()) {
                Path link = Path.of(linkNode.asText());
                try {
                    if (Files.isSymbolicLink(link)) {
                        Files.deleteIfExists(link);
                    }
                } catch (IOException ignored) {
                    // The database delete must still proceed.
                }
            }
            integrationRepository.delete(integration);
        });
        repository.delete(entity);
    }

    private Project withStats(ProjectEntity entity) {
        Project project = mapper.fromEntityToModel(entity);
        project.setProjectId(entity.getName());
        integrationRepository.findByProject_Id(entity.getId()).ifPresent(integration -> {
            project.setIntegrationType(integration.getType());
            project.setBuiltIn("built_in".equals(integration.getType()));
            JsonNode path = integration.getIntegrationParameters() == null
                    ? null : integration.getIntegrationParameters().get("path");
            if (path != null && path.isTextual()) {
                Path configured = Path.of(path.asText());
                Path root = configured.isAbsolute()
                        ? configured
                        : Path.of(properties.getDirectory()).toAbsolutePath().normalize().resolve(configured);
                root = root.toAbsolutePath().normalize();
                project.setFolderPath(root.toString());
                project.setEcosystems(countDirectories(root.resolve("ecosystems")));
                project.setPlans(countFiles(root.resolve("tests/plans"), ".yaml", ".yml"));
                project.setFeatures(countFiles(root.resolve("tests/features"), ".feature"));
            }
        });
        return project;
    }

    private long countDirectories(Path directory) {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        try (var stream = Files.list(directory)) {
            return stream.filter(Files::isDirectory).count();
        } catch (IOException e) {
            return 0;
        }
    }

    private long countFiles(Path directory, String... suffixes) {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        try (var stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString().toLowerCase();
                        for (String suffix : suffixes) {
                            if (name.endsWith(suffix)) {
                                return true;
                            }
                        }
                        return false;
                    })
                    .count();
        } catch (IOException e) {
            return 0;
        }
    }

    private Path attachedPath(String path) {
        Path root = Path.of(properties.getAttachedDirectory()).toAbsolutePath().normalize();
        Path source = Path.of(path).toAbsolutePath().normalize();
        if (!source.startsWith(root) || !Files.isDirectory(source)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Project source must be under " + root);
        }
        return source;
    }

    private OrganizationEntity findOrganization(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }

    private ProjectEntity findEntity(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }
}
