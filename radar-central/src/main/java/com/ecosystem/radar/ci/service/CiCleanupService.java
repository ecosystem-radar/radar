/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.service;

import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.model.ProjectBranchKind;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
import com.ecosystem.radar.tests.plan.history.entity.PlanExecutionHistoryEntity;
import com.ecosystem.radar.tests.plan.history.repository.PlanExecutionHistoryRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CiCleanupService {

    private static final Logger log = LoggerFactory.getLogger(CiCleanupService.class);

    private final ProjectBranchRepository branches;
    private final PlanExecutionHistoryRepository histories;
    private final ProjectBranchService branchService;

    @Value("${radar.ci.cleanup-success-age-hours:48}")
    private long successAgeHours;

    @Value("${radar.ci.cleanup-failure-age-hours:48}")
    private long failureAgeHours;

    public void cleanup() {
        Instant now = Instant.now();
        long minimumAge = Math.min(successAgeHours, failureAgeHours);
        List<ProjectBranchEntity> candidates = branches.findByKindAndCreatedAtBefore(ProjectBranchKind.COMMIT,
                now.minus(minimumAge, ChronoUnit.HOURS));
        for (ProjectBranchEntity branch : candidates) {
            PlanExecutionHistoryEntity latest = histories.findFirstByBranchIdOrderByStartedAtDesc(branch.getId())
                    .orElse(null);
            boolean failed = latest != null && ("FAILED".equals(latest.getStatus())
                    || "STOPPED".equals(latest.getStatus()));
            long ageHours = failed ? failureAgeHours : successAgeHours;
            if (!branch.getCreatedAt().isBefore(now.minus(ageHours, ChronoUnit.HOURS))) continue;
            try {
                branchService.forceDeleteCommitBranch(branch.getProject().getId(), branch.getId());
                log.info("CICleanup removed stale commit branch {} (age {}h)", branch.getName(), ageHours);
            } catch (RuntimeException error) {
                log.warn("CICleanup could not remove commit branch {}: {}", branch.getName(), error.getMessage());
            }
        }
    }
}
