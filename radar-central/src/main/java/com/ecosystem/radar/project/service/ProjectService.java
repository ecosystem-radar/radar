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
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.mapper.ProjectMapper;
import com.ecosystem.radar.project.model.AttachRemoteGitProjectRequest;
import com.ecosystem.radar.project.model.CreateRequest;
import com.ecosystem.radar.project.model.Project;
import com.ecosystem.radar.project.model.UpdateRequest;
import com.ecosystem.radar.project.repository.ProjectRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystems.radar.BuiltinProject;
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
    private final GitProjectService gitProjectService;

    @Transactional(readOnly = true)
    public List<Project> findAll() {
        return repository.findAll().stream().map(this::withStats).toList();
    }

    @Transactional(readOnly = true)
    public List<Project> findAllForOrganization(UUID organizationId) {
        List<Project> projects = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        repository.findById(BuiltinProject.ID).map(this::withStats).ifPresent(project -> {
            projects.add(project);
            seen.add(project.getId());
        });
        repository.findByOrganization_Id(organizationId).stream()
                .filter(entity -> !seen.contains(entity.getId()))
                .map(this::withStats)
                .forEach(projects::add);
        return projects;
    }

    @Transactional(readOnly = true)
    public Project findById(String id) {
        return withStats(findEntity(id));
    }

    public Project create(CreateRequest request) {
        Project project = mapper.fromCreateRequestToModel(request);
        ProjectEntity entity = mapper.fromModelToEntity(project);
        entity.setId(UUID.randomUUID().toString());
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return withStats(repository.save(entity));
    }

    public Project attachRemoteGitProject(AttachRemoteGitProjectRequest request, UUID organizationId, UUID userId) {
        String projectId = UUID.randomUUID().toString();
        GitProjectService.CheckoutResult checkout = gitProjectService.checkoutNew(
                projectId, null, null, request.getUrl(), request.getToken(), request.getBranch(), null);
        String name = checkout.name();
        try {
            if ("radar-project".equals(name)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "The radar-project is built in and cannot be attached");
            }
            if (name.isBlank() || !NAME.matcher(name).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project name");
            }
            if (repository.findByOrganization_IdAndName(organizationId, name).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A project with this name is already attached");
            }
            boolean idUsed = integrationRepository.findAll().stream()
                    .map(ProjectIntegrationEntity::getIntegrationParameters)
                    .filter(parameters -> parameters != null && parameters.hasNonNull("id"))
                    .anyMatch(parameters -> checkout.externalId().equals(parameters.get("id").asText()));
            if (idUsed) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Project id is already attached");
            }
            ProjectEntity entity = new ProjectEntity();
            entity.setId(projectId);
            entity.setName(checkout.name());
            entity.setOrganization(findOrganization(organizationId));
            entity = repository.save(entity);

            JsonNode parameters = JsonNodeFactory.instance.objectNode()
                    .put("id", checkout.externalId())
                    .put("config", "radar-config.yaml")
                    .put("path", checkout.link().toString())
                    .put("link", checkout.link().toString())
                    .put("checkoutPath", checkout.repository().toString())
                    .put("url", checkout.url())
                    .put("token", request.getToken())
                    .put("branch", checkout.branch())
                    .put("radarPath", checkout.radarPath())
                    .put("email", checkout.email())
                    .put("checkoutState", "READY")
                    .put("lastCheckoutAt", java.time.Instant.now().toString());
            ProjectIntegrationEntity integration = new ProjectIntegrationEntity();
            integration.setName(checkout.name());
            integration.setType("git");
            integration.setIntegrationParameters(parameters);
            integration.setProject(entity);
            integrationRepository.save(integration);

            UserEntity user = userRepository.findById(userId).orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required"));
            if (user.getDefaultProject() == null || user.getDefaultProject().isBlank()) {
                user.setDefaultProject(entity.getId());
                userRepository.save(user);
            }
            return withStats(entity);
        } catch (RuntimeException error) {
            gitProjectService.discard(checkout);
            throw error;
        }
    }

    public Project update(String id, UpdateRequest request) {
        ProjectEntity entity = findEntity(id);
        Project incoming = mapper.fromUpdateRequestToModel(request);
        mapper.updateEntityFromModel(incoming, entity);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public void delete(String id) {
        ProjectEntity entity = findEntity(id);
        if (BuiltinProject.ID.equals(entity.getId())) {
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
            JsonNode checkoutNode = integration.getIntegrationParameters() == null
                    ? null : integration.getIntegrationParameters().get("checkoutPath");
            if (checkoutNode != null && checkoutNode.isTextual()) {
                Path checkout = Path.of(checkoutNode.asText()).toAbsolutePath().normalize();
                Path checkouts = Path.of(properties.getDirectory()).toAbsolutePath().normalize().resolve(".checkouts");
                if (checkout.startsWith(checkouts)) {
                    try (var stream = Files.walk(checkout)) {
                        stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                            try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                        });
                    } catch (IOException ignored) {
                        // The database delete must still proceed.
                    }
                }
            }
            integrationRepository.delete(integration);
        });
        repository.delete(entity);
    }

    private Project withStats(ProjectEntity entity) {
        Project project = mapper.fromEntityToModel(entity);
        project.setProjectId(entity.getId());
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
                project.setFeatures(countFiles(root.resolve("tests/features"), ".rfl"));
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

    private OrganizationEntity findOrganization(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }

    private ProjectEntity findEntity(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }
}
