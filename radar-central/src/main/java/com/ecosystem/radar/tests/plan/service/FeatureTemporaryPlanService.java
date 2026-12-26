/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.service;

import lombok.NonNull;
import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.model.PlanItem;
import com.ecosystems.radar.project.ProjectRepository;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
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

    public PlanExecutionHistoryDto start(@NonNull String featureId, @NonNull String ecosystemId,
                                         @NonNull String branchId) {
        return start(featureId, ecosystemId, branchId, Map.of());
    }

    public PlanExecutionHistoryDto start(@NonNull String featureId, @NonNull String ecosystemId,
                                         @NonNull String branchId, @NonNull Map<String, String> variables) {
        String projectId = projects.projectId(featureId);
        String relativeFeature = projects.relativePath(featureId);
        String relativeEcosystem = projects.relativePath(ecosystemId);
        if (!relativeFeature.endsWith(".rfl")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Feature id must point to a .rfl file");
        }
        if (!relativeEcosystem.endsWith(".json")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ecosystem id must point to a .json file");
        }
        if (!Files.isRegularFile(projects.file(featureId, branchId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Feature not found");
        }
        if (!Files.isRegularFile(projects.file(ecosystemId, branchId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ecosystem not found");
        }
        String featureName = projects.name(featureId)
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String featureSlug = relativeFeature.replaceFirst("^tests/features/", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String ecosystemName = projects.name(ecosystemId)
                .replaceAll("[^A-Za-z0-9._-]+", "-");
        String planId = "/" + projectId + "/tests/plans/tmp/" + featureSlug + "-" + ecosystemName + "-tmp-plan.yaml";
        String planName = featureName + " | " + ecosystemName;
        Plan plan = new Plan(planId, projectId, planName, planName,
                "Temporary plan for " + featureId, List.of(new PlanItem(featureId, ecosystemId)));
        return executions.start(plan, branchId, variables);
    }
}
