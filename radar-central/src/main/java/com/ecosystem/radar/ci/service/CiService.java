/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.service;

import com.ecosystem.radar.ci.dto.CiCommitBranchRequest;
import com.ecosystem.radar.ci.dto.CiCommitBranchResponse;
import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import com.ecosystem.radar.projectbranch.model.ProjectBranchKind;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CiService {

    private static final Logger log = LoggerFactory.getLogger(CiService.class);

    private final GitProjectService git;
    private final ProjectBranchService branches;
    private final PlanExecutionFacade executions;

    public List<ProjectBranchDto> refreshMainBranches(@NonNull String planId) {
        String projectId = projectId(planId);
        git.refreshMainBranches(projectId);
        return branches.list(projectId).stream().filter(branch -> ProjectBranchKind.MAIN.equals(branch.kind())).toList();
    }

    public CiCommitBranchResponse createCommitBranchAndRun(@NonNull CiCommitBranchRequest request) {
        String projectId = projectId(request.getPlanId());
        ProjectBranchService.CommitBranchResult result = branches.ensureCommitBranch(projectId,
                request.getSourceBranch(), request.getCommitId(), request.getMergeRequest());
        String branchId = result.branch().id();
        Optional<PlanExecutionHistoryDto> active = executions.history(projectId, branchId).stream()
                .filter(run -> request.getPlanId().equals(run.getPlanId()) && active(run.getStatus()))
                .findFirst();
        if (active.isPresent()) {
            return new CiCommitBranchResponse(result.branch(), active.get());
        }
        try {
            PlanExecutionHistoryDto run = executions.start(request.getPlanId(), branchId,
                    request.getVariables() == null ? Map.of() : request.getVariables());
            return new CiCommitBranchResponse(result.branch(), run);
        } catch (RuntimeException error) {
            if (result.created()) {
                try {
                    branches.delete(projectId, branchId);
                } catch (RuntimeException cleanupError) {
                    log.warn("Could not remove failed CI branch {}: {}", branchId, cleanupError.getMessage());
                }
            }
            throw error;
        }
    }

    private static boolean active(String status) {
        return "QUEUED".equals(status) || "RUNNING".equals(status) || "STOPPING".equals(status);
    }

    private static String projectId(String planId) {
        if (planId == null || planId.isBlank() || !planId.startsWith("/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "planId must be a full plan path");
        }
        String[] parts = planId.split("/");
        if (parts.length < 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "planId must contain a project id");
        }
        try {
            return UUID.fromString(parts[1]).toString();
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "planId contains an invalid project id");
        }
    }
}
