/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.service;

import lombok.NonNull;
import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.usersettings.service.UserSettingsService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectBranchService {

    private final ProjectBranchRepository branches;
    private final ProjectEntityRepository projects;
    private final ProjectIntegrationRepository integrations;
    private final GitProjectService git;
    private final PlanExecutionFacade executions;
    private final UserSettingsService userSettings;

    @Transactional(readOnly = true)
    public List<ProjectBranchDto> list(@NonNull String projectId) {
        requireProject(projectId);
        return branches.findByProject_IdOrderByCreatedAtAsc(projectId).stream().map(this::toDto).toList();
    }

    public ProjectBranchDto create(@NonNull String projectId, @NonNull String name) {
        return create(projectId, name, false);
    }

    public ProjectBranchDto create(@NonNull String projectId, @NonNull String name, boolean main) {
        ProjectEntity project = requireProject(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"local".equals(integration.getType()) && !"gitlab".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported project integration type");
        }
        if ("local".equals(integration.getType()) && !main
                && branches.findByProject_IdOrderByCreatedAtAsc(projectId).stream()
                .anyMatch(branch -> !branch.isMain())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A local project can have only one working branch in addition to its main branches");
        }
        String branchName = requireBranchName(name);
        if (branches.existsByProject_IdAndName(projectId, branchName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch already exists");
        }
        ProjectBranchEntity base = baseBranch(project);
        ProjectBranchEntity branch = newBranch(project, branchName, main);
        branches.saveAndFlush(branch);
        try {
            git.createWorktree(projectId, base.getId(), branch.getId(), branchName, false);
            if ("gitlab".equals(integration.getType())) {
                String url = text(integration, "url");
                String token = text(integration, "token");
                if (url.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "GitLab repository URL is required to create a branch");
                }
                git.pushBranch(projectId, branch.getId(), branchName, url, token);
            }
        } catch (RuntimeException error) {
            try { git.deleteWorktree(projectId, base.getId(), branch.getId(), branchName, true); } catch (RuntimeException ignored) { }
            branches.delete(branch);
            throw error;
        }
        return toDto(branch);
    }

    public void delete(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (branch.isMain()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A main branch cannot be deleted");
        }
        requireNoRunningPlan(projectId, branchId);
        ProjectIntegrationEntity integration = integration(projectId);
        if ("gitlab".equals(integration.getType())) {
            String url = text(integration, "url");
            String token = text(integration, "token");
            if (!url.isBlank()) {
                git.deleteRemoteBranch(projectId, branch.getId(), branch.getName(), url, token);
            }
        }
        removeBranch(project, branch);
    }

    public ProjectBranchDto merge(@NonNull String projectId, @NonNull String branchId) {
        return merge(projectId, branchId, null);
    }

    public ProjectBranchDto merge(@NonNull String projectId, @NonNull String branchId, @Nullable String targetBranchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (branch.isMain()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A main branch cannot be merged");
        }
        ProjectBranchEntity target;
        if (targetBranchId == null || targetBranchId.isBlank()) {
            target = baseBranch(project);
        } else {
            target = requireBranch(project, UUID.fromString(targetBranchId).toString());
            if (!target.isMain()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Merge target must be a main branch");
            }
        }
        requireNoRunningPlan(projectId, branchId);
        ProjectIntegrationEntity integration = integration(projectId);
        if ("local".equals(integration.getType())) {
            git.commitBranch(projectId, branch.getId(), "Save changes in " + branch.getName());
            git.mergeIntoMain(projectId, target.getId(), branch.getName(),
                    "Merge branch '" + branch.getName() + "'");
            ProjectBranchDto result = toDto(target);
            removeBranch(project, branch);
            return result;
        }
        if ("gitlab".equals(integration.getType())) {
            String url = text(integration, "url");
            String token = text(integration, "token");
            if (url.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "GitLab repository URL is required to create a merge request");
            }
            git.commitBranch(projectId, branch.getId(), "Save changes in " + branch.getName());
            git.pushBranch(projectId, branch.getId(), branch.getName(), url, token);
            git.createMergeRequest(projectId, branch.getName(), target.getName());
            return toDto(target);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported project integration type");
    }

    public ProjectBranchDto markMain(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (!branch.isMain()) {
            branch.setMain(true);
            branches.saveAndFlush(branch);
        }
        return toDto(branch);
    }

    public ProjectBranchEntity createMainBranch(@NonNull ProjectEntity project, @NonNull String branchId, @NonNull String name) {
        ProjectBranchEntity branch = new ProjectBranchEntity();
        branch.setId(branchId);
        branch.setProject(project);
        branch.setName(name);
        branch.setMain(true);
        branch.setCreatedAt(Instant.now());
        return branch;
    }

    public void importRemoteBranches(@NonNull ProjectEntity project, @NonNull List<String> names) {
        ProjectBranchEntity base = baseBranch(project);
        for (String name : names) {
            if (name == null || name.isBlank() || branches.existsByProject_IdAndName(project.getId(), name)) continue;
            ProjectBranchEntity branch = newBranch(project, name, false);
            branches.saveAndFlush(branch);
            try {
                git.createWorktree(project.getId(), base.getId(), branch.getId(), name, true);
            } catch (RuntimeException error) {
                branches.delete(branch);
                throw error;
            }
        }
    }

    public void syncGitLab(@NonNull ProjectEntity project) {
        ProjectIntegrationEntity integration = integration(project.getId());
        if (!"gitlab".equals(integration.getType())) return;
        String url = text(integration, "url");
        String token = text(integration, "token");
        if (url.isBlank()) return;
        ProjectBranchEntity base = baseBranch(project);
        git.fetchRemote(project.getId(), base.getId(), url, token);
        importRemoteBranches(project, git.remoteBranches(project.getId(), base.getId()));
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity requireBranch(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        return requireBranch(project, branchId);
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity requireBranch(@NonNull ProjectEntity project, @NonNull String branchId) {
        return branches.findByIdAndProject_Id(branchId, project.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity requireBranch(@NonNull String branchId) {
        return branches.findById(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity baseBranch(@NonNull ProjectEntity project) {
        return branches.findFirstByProject_IdAndMainTrueOrderByCreatedAtAsc(project.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Project has no main branch"));
    }

    public ProjectBranchDto toDto(@NonNull ProjectBranchEntity entity) {
        return new ProjectBranchDto(entity.getId(), entity.getName(), entity.isMain());
    }

    private ProjectBranchEntity newBranch(ProjectEntity project, String name, boolean main) {
        ProjectBranchEntity branch = new ProjectBranchEntity();
        branch.setId(UUID.randomUUID().toString());
        branch.setProject(project);
        branch.setName(name);
        branch.setMain(main);
        branch.setCreatedAt(Instant.now());
        return branch;
    }

    private void requireNoRunningPlan(String projectId, String branchId) {
        if (executions.history(projectId, branchId.toString()).stream()
                .anyMatch(run -> "QUEUED".equals(run.getStatus()) || "RUNNING".equals(run.getStatus())
                        || "STOPPING".equals(run.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A plan is running on this branch; wait for it to finish before changing the branch");
        }
    }

    private void removeBranch(ProjectEntity project, ProjectBranchEntity branch) {
        git.deleteWorktree(project.getId(), baseBranch(project).getId(), branch.getId(), branch.getName(), true);
        branches.delete(branch);
        userSettings.removeBranch(project.getId(), branch.getId());
    }

    private String requireBranchName(String name) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Branch name is required");
        }
        String value = name.trim();
        git.validateBranchName(value);
        return value;
    }

    private ProjectEntity requireProject(String projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    private ProjectIntegrationEntity integration(String projectId) {
        return integrations.findByProject_Id(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
    }

    private static String text(ProjectIntegrationEntity integration, String key) {
        if (integration.getIntegrationParameters() == null) return "";
        var value = integration.getIntegrationParameters().get(key);
        return value != null && value.isTextual() ? value.asText() : "";
    }
}
