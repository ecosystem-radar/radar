/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.project.service;

import lombok.NonNull;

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
import com.ecosystem.radar.runner.repository.RunnerRepository;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.repository.UserRepository;
import com.ecosystem.radar.usersettings.service.UserSettingsService;
import com.ecosystems.radar.RadarProject;
import com.ecosystems.radar.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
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
    private final ProjectRepository projectFiles;
    private final ProjectMapper mapper;
    private final GitProjectService gitProjectService;
    private final UserSettingsService userSettings;
    private final UserRepository users;
    private final RunnerRepository runners;

    @Transactional(readOnly = true)
    public List<Project> findAll() {
        return repository.findAll().stream().map(this::withStats).toList();
    }

    @Transactional(readOnly = true)
    public Project findById(@NonNull String id) {
        return withStats(findEntity(id));
    }

    @Transactional(readOnly = true)
    public String defaultOrganizationId() {
        return users.findFirstByOrderByIdAsc()
                .map(UserEntity::getOrganizationId)
                .or(() -> organizationRepository.findFirstByOrderByIdAsc().map(OrganizationEntity::getId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No organization configured"));
    }

    /** Creates a local project: local integration, main branch and a real Git repository. */
    public Project create(@NonNull CreateRequest request) {
        Project model = mapper.fromCreateRequestToModel(request);
        ProjectEntity entity = mapper.fromModelToEntity(model);
        String projectId = UUID.randomUUID().toString();
        String initialBranchId = UUID.randomUUID().toString();
        entity.setId(projectId);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        runners.findFirstByDefaultRunnerTrue().ifPresent(entity::setRunner);
        repository.saveAndFlush(entity);
        try {
            ProjectBranchEntity main = branchService.createMainBranch(entity, initialBranchId, "main");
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
            gitProjectService.initializeLocal(projectId, initialBranchId, "main", entity.getName(), true);
            return withStats(entity);
        } catch (RuntimeException error) {
            removeProjectFiles(projectId);
            throw error;
        }
    }

    public Project attachRemoteGitProject(@NonNull AttachRemoteGitProjectRequest request, @NonNull String organizationId) {
        if (request.getUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Git repository URL is required");
        }
        String temporaryProjectId = UUID.randomUUID().toString();
        String initialBranchId = UUID.randomUUID().toString();
        GitProjectService.GitLabImport imported;
        try {
            imported = gitProjectService.cloneGitLab(temporaryProjectId, initialBranchId, request.getBranch(),
                    request.getUrl(), request.getToken());
        } catch (RuntimeException error) {
            removeProjectFiles(temporaryProjectId);
            throw error;
        }
        String projectId;
        try {
            projectId = UUID.fromString(imported.externalId()).toString();
        } catch (IllegalArgumentException error) {
            removeProjectFiles(temporaryProjectId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "project.id must be a UUID", error);
        }
        if (!projectId.equals(temporaryProjectId)) {
            if (repository.existsById(projectId) || Files.exists(projectFiles.root().resolve(projectId))) {
                removeProjectFiles(temporaryProjectId);
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Project id is already attached");
            }
            try {
                Files.move(projectFiles.projectDirectory(temporaryProjectId), projectFiles.root().resolve(projectId).normalize());
            } catch (IOException error) {
                removeProjectFiles(temporaryProjectId);
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Could not prepare project workspace: " + error.getMessage(), error);
            }
        }
        try {
            String name = imported.name();
            if ("radar-project".equals(name)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "The radar-project is reserved and cannot be attached");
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
            runners.findFirstByDefaultRunnerTrue().ifPresent(entity::setRunner);
            repository.saveAndFlush(entity);

            ProjectBranchEntity main = branchService.createMainBranch(entity, initialBranchId, imported.branch());
            branchRepository.saveAndFlush(main);
            branchService.importRemoteBranches(entity, imported.branches().stream()
                    .filter(branch -> !branch.equals(imported.branch())).toList());

            ProjectIntegrationEntity integration = new ProjectIntegrationEntity();
            integration.setName(name);
            integration.setType("gitlab");
            integration.setIntegrationParameters(JsonNodeFactory.instance.objectNode()
                    .put("id", projectId)
                    .put("name", name)
                    .put("url", request.getUrl())
                    .put("baseUrl", gitProjectService.gitlabBaseUrl(request.getUrl()))
                    .put("token", request.getToken())
                    .put("branch", imported.branch())
                    .put("checkoutState", "READY")
                    .put("lastCheckoutAt", Instant.now().toString()));
            integration.setProject(entity);
            integrationRepository.save(integration);
            return withStats(entity);
        } catch (RuntimeException error) {
            removeProjectFiles(projectId);
            throw error;
        }
    }

    public Project update(@NonNull String id, @NonNull UpdateRequest request) {
        ProjectEntity entity = findEntity(id);
        Project incoming = mapper.fromUpdateRequestToModel(request);
        mapper.updateEntityFromModel(incoming, entity);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public Project setRunner(@NonNull String id, @Nullable String runnerId) {
        ProjectEntity entity = findEntity(id);
        if (runnerId == null || runnerId.isBlank()) {
            entity.setRunner(null);
        } else {
            entity.setRunner(runners.findById(runnerId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Runner not found")));
        }
        return withStats(repository.save(entity));
    }

    public void delete(@NonNull String id) {
        ProjectEntity entity = findEntity(id);
        if (RadarProject.ID.equals(entity.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The radar-project is reserved and cannot be deleted");
        }
        integrationRepository.findByProject_Id(id).ifPresent(integrationRepository::delete);
        repository.delete(entity);
        userSettings.removeProject(id);
        removeProjectFiles(id);
    }

    private Project withStats(ProjectEntity entity) {
        Project project = mapper.fromEntityToModel(entity);
        project.setCanDelete(!RadarProject.ID.equals(entity.getId()));
        project.setSizeBytes(folderSize(projectFiles.root().resolve(entity.getId())));
        integrationRepository.findByProject_Id(entity.getId()).ifPresent(integration -> {
            project.setIntegrationType(integration.getType());
            branchRepository.findFirstByProject_IdAndKindOrderByCreatedAtAsc(entity.getId(), "main").ifPresent(main -> {
                Path branch = projectFiles.branchRoot(entity.getId(), main.getId().toString());
                project.setFolderPath(branch.toString());
                Path root = ProjectRepository.radarRoot(branch);
                project.setEcosystems(countFiles(root.resolve("ecosystems/definitions"), ".json"));
                project.setPlans(countFiles(root.resolve("tests/plans"), ".yaml", ".yml"));
                project.setFeatures(countFiles(root.resolve("tests/features"), ".rfl"));
            });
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

    private long folderSize(Path directory) {
        if (directory == null || !Files.isDirectory(directory)) return 0;
        try (var stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .mapToLong(path -> {
                        try { return Files.size(path); } catch (IOException ignored) { return 0L; }
                    })
                    .sum();
        } catch (IOException | RuntimeException ignored) {
            return 0;
        }
    }

    private OrganizationEntity findOrganization(String id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }

    private ProjectEntity findEntity(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }
}
