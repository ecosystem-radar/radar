/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.project.service;

import com.ecosystem.radar.organization.entity.OrganizationEntity;
import com.ecosystem.radar.organization.repository.OrganizationRepository;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.mapper.ProjectMapper;
import com.ecosystem.radar.project.model.AttachRemoteGitProjectRequest;
import com.ecosystem.radar.project.model.CreateRequest;
import com.ecosystem.radar.project.model.Project;
import com.ecosystem.radar.project.model.UpdateRequest;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.repository.UserRepository;
import com.ecosystems.radar.BuiltinProject;
import com.ecosystems.radar.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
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

    private final ProjectEntityRepository repository;
    private final ProjectIntegrationRepository integrationRepository;
    private final ProjectBranchRepository branchRepository;
    private final ProjectBranchService branchService;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final ProjectRepository projectFiles;
    private final ProjectMapper mapper;
    private final GitProjectService gitProjectService;

    @Transactional(readOnly = true)
    public List<Project> findAll() {
        return repository.findAll().stream().map(this::withStats).toList();
    }

    @Transactional(readOnly = true)
    public List<Project> findAllForOrganization(UUID organizationId) {
        List<Project> projects = new ArrayList<>();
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

    /** Creates a local project: local integration, main branch and a real Git repository. */
    public Project create(CreateRequest request) {
        Project model = mapper.fromCreateRequestToModel(request);
        ProjectEntity entity = mapper.fromModelToEntity(model);
        String projectId = UUID.randomUUID().toString();
        UUID mainBranchId = UUID.randomUUID();
        entity.setId(projectId);
        entity.setMainBranchId(mainBranchId);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        repository.saveAndFlush(entity);
        try {
            ProjectBranchEntity main = branchService.createMainBranch(entity, mainBranchId, "main");
            branchRepository.saveAndFlush(main);
            ProjectIntegrationEntity integration = new ProjectIntegrationEntity();
            integration.setName(entity.getName());
            integration.setType("local");
            integration.setIntegrationParameters(JsonNodeFactory.instance.objectNode()
                    .put("path", projectId)
                    .put("checkoutState", "READY")
                    .put("lastCheckoutAt", Instant.now().toString()));
            integration.setProject(entity);
            integrationRepository.save(integration);
            gitProjectService.initializeLocal(projectId, mainBranchId, "main", entity.getName(), true);
            return withStats(entity);
        } catch (RuntimeException error) {
            removeProjectFiles(projectId);
            throw error;
        }
    }

    public Project attachRemoteGitProject(AttachRemoteGitProjectRequest request, UUID organizationId, UUID userId) {
        if (request.getUrl() == null || request.getUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git repository URL is required");
        }
        String projectId = UUID.randomUUID().toString();
        UUID mainBranchId = UUID.randomUUID();
        GitProjectService.GitLabImport imported;
        try {
            imported = gitProjectService.cloneGitLab(projectId, mainBranchId, request.getBranch(), request.getUrl(),
                    request.getToken(), null, null);
        } catch (RuntimeException error) {
            removeProjectFiles(projectId);
            throw error;
        }
        try {
            String name = imported.name();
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
                    .anyMatch(parameters -> imported.externalId().equals(parameters.get("id").asText()));
            if (idUsed) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Project id is already attached");
            }
            ProjectEntity entity = new ProjectEntity();
            entity.setId(projectId);
            entity.setName(name);
            entity.setOrganization(findOrganization(organizationId));
            entity.setMainBranchId(mainBranchId);
            repository.saveAndFlush(entity);

            ProjectBranchEntity main = branchService.createMainBranch(entity, mainBranchId, imported.branch());
            branchRepository.saveAndFlush(main);
            branchService.importRemoteBranches(entity, imported.branches().stream()
                    .filter(branch -> !branch.equals(imported.branch())).toList());

            ProjectIntegrationEntity integration = new ProjectIntegrationEntity();
            integration.setName(name);
            integration.setType("gitlab");
            integration.setIntegrationParameters(JsonNodeFactory.instance.objectNode()
                    .put("id", imported.externalId())
                    .put("name", name)
                    .put("url", request.getUrl())
                    .put("token", request.getToken())
                    .put("branch", imported.branch())
                    .put("radarPath", imported.radarPath())
                    .put("checkoutState", "READY")
                    .put("lastCheckoutAt", Instant.now().toString()));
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
            removeProjectFiles(projectId);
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
        integrationRepository.findByProject_Id(id).ifPresent(integrationRepository::delete);
        repository.delete(entity);
        removeProjectFiles(id);
    }

    private Project withStats(ProjectEntity entity) {
        Project project = mapper.fromEntityToModel(entity);
        integrationRepository.findByProject_Id(entity.getId()).ifPresent(integration -> {
            project.setIntegrationType(integration.getType());
            project.setBuiltIn(BuiltinProject.ID.equals(entity.getId()));
            if (entity.getMainBranchId() != null) {
                Path root = projectFiles.branchRoot(entity.getId(), entity.getMainBranchId().toString());
                project.setFolderPath(root.toString());
                project.setEcosystems(countDirectories(root.resolve("ecosystems")));
                project.setPlans(countFiles(root.resolve("tests/plans"), ".yaml", ".yml"));
                project.setFeatures(countFiles(root.resolve("tests/features"), ".rfl"));
            }
        });
        return project;
    }

    private void removeProjectFiles(String projectId) {
        try {
            Path root = projectFiles.root().resolve(projectId).normalize();
            if (!Files.exists(root)) return;
            try (var stream = Files.walk(root)) {
                stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                });
            }
        } catch (IOException ignored) {
            // Filesystem cleanup is best effort; the database state is authoritative.
        }
    }

    private long countDirectories(Path directory) {
        if (!Files.isDirectory(directory)) return 0;
        try (var stream = Files.list(directory)) {
            return stream.filter(Files::isDirectory).count();
        } catch (IOException e) {
            return 0;
        }
    }

    private long countFiles(Path directory, String... suffixes) {
        if (!Files.isDirectory(directory)) return 0;
        try (var stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString().toLowerCase();
                        for (String suffix : suffixes) {
                            if (name.endsWith(suffix)) return true;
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
