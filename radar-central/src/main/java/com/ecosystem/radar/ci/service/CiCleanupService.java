/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.service;

import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.model.ProjectBranchKind;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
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
    private final ProjectBranchService branchService;

    @Value("${radar.ci.cleanup-age-hours:6}")
    private long cleanupAgeHours;

    public void cleanup() {
        Instant cutoff = Instant.now().minus(cleanupAgeHours, ChronoUnit.HOURS);
        List<ProjectBranchEntity> stale = branches.findByKindAndCreatedAtBefore(ProjectBranchKind.COMMIT, cutoff);
        for (ProjectBranchEntity branch : stale) {
            try {
                branchService.forceDeleteCommitBranch(branch.getProject().getId(), branch.getId());
                log.info("CICleanup removed stale commit branch {}", branch.getName());
            } catch (RuntimeException error) {
                log.warn("CICleanup could not remove commit branch {}: {}", branch.getName(), error.getMessage());
            }
        }
    }
}
