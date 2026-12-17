/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.service;

import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

    @Transactional(readOnly = true)
    public List<ProjectBranchDto> list(String projectId) {
        requireProject(projectId);
        return branches.findByProject_IdOrderByCreatedAtAsc(projectId).stream().map(this::toDto).toList();
    }

    public ProjectBranchDto create(String projectId, String name) {
        ProjectEntity project = requireProject(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"local".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Branches of GitLab projects are managed in GitLab");
        }
        if (branches.findByProject_IdOrderByCreatedAtAsc(projectId).size() >= 2) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A local project can have only one branch in addition to main");
        }
        String branchName = requireBranchName(name);
        if (branches.existsByProject_IdAndName(projectId, branchName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch already exists");
        }
        ProjectBranchEntity branch = newBranch(project, branchName);
        branches.saveAndFlush(branch);
        try {
            git.createWorktree(projectId, project.getMainBranchId(), branch.getId(), branchName, false);
        } catch (RuntimeException error) {
            branches.delete(branch);
            throw error;
        }
        return toDto(branch);
    }

    public void delete(String projectId, UUID branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (isMain(project, branch)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The main branch cannot be deleted");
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

    public ProjectBranchDto merge(String projectId, UUID branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"local".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "GitLab branches are merged in GitLab");
        }
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (isMain(project, branch)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The main branch cannot be merged");
        }
        requireNoRunningPlan(projectId, branchId);
        git.commitBranch(projectId, branch.getId(), "Save changes in " + branch.getName());
        git.mergeIntoMain(projectId, project.getMainBranchId(), branch.getName(),
                "Merge branch '" + branch.getName() + "'");
        ProjectBranchEntity main = branches.findById(project.getMainBranchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Main branch is missing"));
        ProjectBranchDto result = toDto(main);
        removeBranch(project, branch);
        return result;
    }

    public ProjectBranchEntity createMainBranch(ProjectEntity project, UUID branchId, String name) {
        ProjectBranchEntity branch = new ProjectBranchEntity();
        branch.setId(branchId);
        branch.setProject(project);
        branch.setName(name);
        branch.setCreatedAt(Instant.now());
        return branch;
    }

    public void importRemoteBranches(ProjectEntity project, List<String> names) {
        for (String name : names) {
            if (name == null || name.isBlank() || branches.existsByProject_IdAndName(project.getId(), name)) continue;
            ProjectBranchEntity branch = newBranch(project, name);
            branches.saveAndFlush(branch);
            try {
                git.createWorktree(project.getId(), project.getMainBranchId(), branch.getId(), name, true);
            } catch (RuntimeException error) {
                branches.delete(branch);
                throw error;
            }
        }
    }

    public void syncGitLab(ProjectEntity project) {
        ProjectIntegrationEntity integration = integration(project.getId());
        if (!"gitlab".equals(integration.getType())) return;
        String url = text(integration, "url");
        String token = text(integration, "token");
        if (url.isBlank()) return;
        git.fetchRemote(project.getId(), project.getMainBranchId(), url, token);
        importRemoteBranches(project, git.remoteBranches(project.getId(), project.getMainBranchId()));
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity requireBranch(String projectId, UUID branchId) {
        ProjectEntity project = requireProject(projectId);
        return requireBranch(project, branchId);
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity requireBranch(ProjectEntity project, UUID branchId) {
        return branches.findByIdAndProject_Id(branchId, project.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity requireBranch(UUID branchId) {
        return branches.findById(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
    }

    @Transactional(readOnly = true)
    public ProjectBranchEntity mainBranch(ProjectEntity project) {
        if (project.getMainBranchId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Project has no main branch");
        }
        return branches.findById(project.getMainBranchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Main branch is missing"));
    }

    public boolean isMain(ProjectEntity project, ProjectBranchEntity branch) {
        return project.getMainBranchId() != null && project.getMainBranchId().equals(branch.getId());
    }

    public ProjectBranchDto toDto(ProjectBranchEntity entity) {
        ProjectEntity project = entity.getProject();
        boolean main = project.getMainBranchId() != null && project.getMainBranchId().equals(entity.getId());
        return new ProjectBranchDto(entity.getId(), entity.getName(), main);
    }

    private ProjectBranchEntity newBranch(ProjectEntity project, String name) {
        ProjectBranchEntity branch = new ProjectBranchEntity();
        branch.setId(UUID.randomUUID());
        branch.setProject(project);
        branch.setName(name);
        branch.setCreatedAt(Instant.now());
        return branch;
    }

    private void requireNoRunningPlan(String projectId, UUID branchId) {
        if (executions.history(projectId, branchId.toString()).stream()
                .anyMatch(run -> "QUEUED".equals(run.getStatus()) || "RUNNING".equals(run.getStatus())
                        || "STOPPING".equals(run.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A plan is running on this branch; wait for it to finish before changing the branch");
        }
    }

    private void removeBranch(ProjectEntity project, ProjectBranchEntity branch) {
        git.deleteWorktree(project.getId(), project.getMainBranchId(), branch.getId(), branch.getName(), true);
        branches.delete(branch);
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
