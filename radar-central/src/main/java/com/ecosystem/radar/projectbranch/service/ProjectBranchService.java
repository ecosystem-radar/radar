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
import com.ecosystem.radar.projectbranch.model.ProjectBranchKind;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.history.service.PlanExecutionHistoryService;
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
    private final PlanExecutionHistoryService histories;
    private final UserSettingsService userSettings;

    public record CommitBranchResult(ProjectBranchDto branch, boolean created) {
    }

    @Transactional(readOnly = true)
    public List<ProjectBranchDto> list(@NonNull String projectId) {
        requireProject(projectId);
        return branches.findByProject_IdOrderByCreatedAtAsc(projectId).stream().map(this::toDto).toList();
    }

    public ProjectBranchDto create(@NonNull String projectId, @NonNull String name) {
        return create(projectId, name, null, null);
    }

    public ProjectBranchDto create(@NonNull String projectId, @NonNull String name,
                                   @Nullable Boolean autoMerge, @Nullable String userId) {
        ProjectEntity project = requireProject(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"local".equals(integration.getType()) && !"gitlab".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported project integration type");
        }
        if ("local".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Local projects use a single main branch and do not create branches");
        }
        String branchName = requireBranchName(name);
        if (branches.existsByProject_IdAndName(projectId, branchName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch already exists");
        }
        ProjectBranchEntity base = baseBranch(project);
        ProjectBranchEntity branch = newBranch(project, branchName, ProjectBranchKind.NORMAL);
        branch.setAutoMerge(resolveAutoMerge(autoMerge, userId));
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

    /**
     * Ensures a read-only branch pinned to one commit of a source branch.
     * The branch is local to Radar and is never pushed to GitLab.
     */
    public CommitBranchResult ensureCommitBranch(@NonNull String projectId, @NonNull String sourceBranch,
                                                 @NonNull String commitId, @Nullable String mergeRequest) {
        ProjectEntity project = requireProject(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"gitlab".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Commit branches require a GitLab project");
        }
        String source = requireBranchName(sourceBranch);
        ProjectBranchEntity base = baseBranch(project);
        String commit = git.resolveCommit(projectId, base.getId(), source, commitId);
        ProjectBranchEntity existing = branches
                .findByProject_IdAndKindAndCommitId(projectId, ProjectBranchKind.COMMIT, commit)
                .orElse(null);
        if (existing != null) {
            if (existing.getMergeRequest() == null) {
                String relative = normalizeMergeRequest(mergeRequest);
                if (relative == null) relative = git.resolveMergeRequestPath(projectId, commit);
                if (relative != null) {
                    existing.setMergeRequest(relative);
                    branches.save(existing);
                }
            }
            return new CommitBranchResult(toDto(existing), false);
        }
        String branchName = commitBranchName(projectId, commit);
        ProjectBranchEntity branch = newBranch(project, branchName, ProjectBranchKind.COMMIT);
        branch.setCommitId(commit);
        branch.setSourceBranch(source);
        String relative = normalizeMergeRequest(mergeRequest);
        if (relative == null) relative = git.resolveMergeRequestPath(projectId, commit);
        branch.setMergeRequest(relative);
        branches.saveAndFlush(branch);
        try {
            git.createCommitWorktree(projectId, base.getId(), branch.getId(), branchName, commit);
        } catch (RuntimeException error) {
            branches.delete(branch);
            throw error;
        }
        return new CommitBranchResult(toDto(branch), true);
    }

    /** Pulls remote changes into the branch worktree on demand. */
    public ProjectBranchDto pull(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (branch.isMain()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The main branch is pulled automatically; pull a feature branch instead");
        }
        if (branch.isCommit()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A commit branch is read-only");
        }
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"gitlab".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Pulling branches requires a GitLab project");
        }
        String url = text(integration, "url");
        String token = text(integration, "token");
        if (url.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "GitLab repository URL is required to pull a branch");
        }
        git.pullBranch(projectId, branch.getId(), branch.getName(), url, token);
        return toDto(branch);
    }

    /** Pushes the branch worktree to GitLab on demand. */
    public ProjectBranchDto push(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (branch.isMain()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The main branch is read-only; create a branch and push it instead");
        }
        if (branch.isCommit()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A commit branch is read-only");
        }
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"gitlab".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Pushing branches requires a GitLab project");
        }
        String url = text(integration, "url");
        String token = text(integration, "token");
        if (url.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "GitLab repository URL is required to push a branch");
        }
        git.pushBranch(projectId, branch.getId(), branch.getName(), url, token);
        return toDto(branch);
    }

    public void delete(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (branch.isMain()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A main branch cannot be deleted");
        }
        requireNoRunningPlan(projectId, branchId);
        if (branch.isCommit()) {
            removeBranch(project, branch, true);
            return;
        }
        ProjectIntegrationEntity integration = integration(projectId);
        if ("gitlab".equals(integration.getType())) {
            String url = text(integration, "url");
            String token = text(integration, "token");
            if (!url.isBlank()) {
                git.deleteRemoteBranch(projectId, branch.getId(), branch.getName(), url, token);
            }
        }
        removeBranch(project, branch, false);
    }

    /** Used by CICleanupRoute for leftover commit branches; no remote branch exists. */
    public void forceDeleteCommitBranch(@NonNull String projectId, @NonNull String branchId) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (!branch.isCommit()) return;
        removeBranch(project, branch, true);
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
        if (branch.isCommit()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A commit branch cannot be merged");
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
            removeBranch(project, branch, false);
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
            git.createMergeRequest(projectId, branch.getName(), target.getName(),
                    Boolean.TRUE.equals(branch.getAutoMerge()));
            return toDto(target);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported project integration type");
    }

    public ProjectBranchDto updateAutoMerge(@NonNull String projectId, @NonNull String branchId, boolean autoMerge) {
        ProjectEntity project = requireProject(projectId);
        ProjectBranchEntity branch = requireBranch(project, branchId);
        if (!ProjectBranchKind.NORMAL.equals(branch.getKind())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only normal branches can use auto-merge");
        }
        branch.setAutoMerge(autoMerge);
        branches.saveAndFlush(branch);
        return toDto(branch);
    }

    public ProjectBranchEntity createMainBranch(@NonNull ProjectEntity project, @NonNull String branchId, @NonNull String name) {
        ProjectBranchEntity branch = new ProjectBranchEntity();
        branch.setId(branchId);
        branch.setProject(project);
        branch.setName(name);
        branch.setKind(ProjectBranchKind.MAIN);
        branch.setCreatedAt(Instant.now());
        return branch;
    }

    public void importRemoteBranches(@NonNull ProjectEntity project, @NonNull List<String> names) {
        ProjectBranchEntity base = baseBranch(project);
        for (String name : names) {
            if (name == null || name.isBlank() || branches.existsByProject_IdAndName(project.getId(), name)) continue;
            ProjectBranchEntity branch = newBranch(project, name, ProjectBranchKind.NORMAL);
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
        return branches.findFirstByProject_IdAndKindOrderByCreatedAtAsc(project.getId(), ProjectBranchKind.MAIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Project has no main branch"));
    }

    public ProjectBranchDto toDto(@NonNull ProjectBranchEntity entity) {
        String mergeRequest = entity.getMergeRequest();
        PlanExecutionHistoryDto latest = entity.isCommit() ? histories.latestBranchRun(entity.getId()) : null;
        String buildStatus = latest == null ? null : latest.getStatus();
        String mergeRequestUrl = git.mergeRequestUrl(entity.getProjectId(), mergeRequest);
        String pipelineUrl = git.pipelineUrl(entity.getProjectId(), entity.getCommitId(), mergeRequestUrl);
        String commitMessage = null;
        if (entity.isCommit() && entity.getCommitId() != null) {
            ProjectBranchEntity base = baseBranch(entity.getProject());
            commitMessage = git.commitMessage(entity.getProjectId(), base.getId(), entity.getCommitId());
        }
        return new ProjectBranchDto(entity.getId(), entity.getName(), entity.getKind(), writable(entity),
                entity.getCommitId(), commitMessage, entity.getSourceBranch(), mergeRequest, mergeRequestUrl, buildStatus,
                entity.getAutoMerge(), entity.getCreatedAt(), latest == null ? null : latest.getStartedAt(),
                latest == null ? null : latest.getFinishedAt(), pipelineUrl);
    }

    private boolean resolveAutoMerge(@Nullable Boolean explicit, @Nullable String userId) {
        if (explicit != null) return explicit;
        if (userId == null) return false;
        try {
            return userSettings.find(userId).isAutoMergeMergeRequests();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean writable(ProjectBranchEntity branch) {
        if (branch.isCommit()) return false;
        if (!branch.isMain()) return true;
        return "local".equals(integration(branch.getProject().getId()).getType());
    }

    private ProjectBranchEntity newBranch(ProjectEntity project, String name, String kind) {
        ProjectBranchEntity branch = new ProjectBranchEntity();
        branch.setId(UUID.randomUUID().toString());
        branch.setProject(project);
        branch.setName(name);
        branch.setKind(kind);
        branch.setCreatedAt(Instant.now());
        return branch;
    }

    private String commitBranchName(String projectId, String commit) {
        String base = "ci-" + commit.substring(0, Math.min(12, commit.length()));
        String name = base;
        while (branches.existsByProject_IdAndName(projectId, name)) {
            name = base + "-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return name;
    }

    private @Nullable String normalizeMergeRequest(@Nullable String value) {
        if (value == null || value.isBlank()) return null;
        String relative = value.trim();
        if (relative.contains("://") || relative.startsWith("//") || relative.chars().anyMatch(Character::isWhitespace)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "mergeRequest must be a relative GitLab merge request path");
        }
        return relative.startsWith("/") ? relative : "/" + relative;
    }

    private void requireNoRunningPlan(String projectId, String branchId) {
        if (executions.history(projectId, branchId.toString()).stream()
                .anyMatch(run -> "QUEUED".equals(run.getStatus()) || "RUNNING".equals(run.getStatus())
                        || "STOPPING".equals(run.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A plan is running on this branch; wait for it to finish before changing the branch");
        }
    }

    private void removeBranch(ProjectEntity project, ProjectBranchEntity branch, boolean deleteHistories) {
        git.deleteWorktree(project.getId(), baseBranch(project).getId(), branch.getId(), branch.getName(), true);
        if (deleteHistories) histories.deleteByBranchId(branch.getId());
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
