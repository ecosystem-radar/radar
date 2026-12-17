/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.service;

import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.model.PlanItem;
import com.ecosystems.radar.project.ProjectBranchContext;
import com.ecosystems.radar.project.ProjectRepository;
import java.nio.file.Files;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Builds the transient one-feature plan used for feature runs; it never writes into the branch. */
@Service
@RequiredArgsConstructor
public class FeatureTemporaryPlanService {

    private final ProjectRepository projects;
    private final PlanExecutionFacade executions;

    public PlanExecutionHistoryDto start(String featureId, String ecosystemId, String branchId) {
        ProjectBranchContext.set(branchId);
        String projectId = projects.projectId(featureId);
        String relativeFeature = projects.relativePath(featureId);
        String relativeEcosystem = projects.relativePath(ecosystemId);
        if (!relativeFeature.endsWith(".rfl")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Feature id must point to a .rfl file");
        }
        if (!relativeEcosystem.endsWith(".json")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ecosystem id must point to a .json file");
        }
        if (!Files.isRegularFile(projects.file(featureId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Feature not found");
        }
        if (!Files.isRegularFile(projects.file(ecosystemId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ecosystem not found");
        }
        String featureName = relativeFeature.substring(relativeFeature.lastIndexOf('/') + 1)
                .replaceFirst("\\.rfl$", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String featureSlug = relativeFeature.replaceFirst("^tests/features/", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String ecosystemName = relativeEcosystem.substring(relativeEcosystem.lastIndexOf('/') + 1)
                .replaceFirst("\\.json$", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String planId = "/" + projectId + "/tests/plans/tmp/" + featureSlug + "-" + ecosystemName + "-tmp-plan.yaml";
        Plan plan = new Plan(planId, projectId, featureName + "-tmp-plan", featureName + " temporary plan",
                "Temporary plan for " + featureId, List.of(new PlanItem(featureId, ecosystemId)));
        return executions.start(plan, branchId);
    }
}
