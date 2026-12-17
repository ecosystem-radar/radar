/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.model;

import com.ecosystems.radar.plan.model.PlanExecutionResult;
import com.ecosystems.radar.plan.model.PlanItemExecutionResult;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/** Persisted progress state, serialized into the plan execution history row. */
@Data
public class PlanRunState {
    private String id;
    private String planId;
    private String branchId;
    private String name;
    private String status;
    private String startedAt;
    private int totalFeatures;
    private int completedFeatures;
    private int currentFeatureIndex = -1;
    private String currentFeatureId;
    private String currentEcosystemId;
    private String currentGroundId;
    private List<PlanItemExecutionResult> features = new ArrayList<>();
    private List<PlanItemExecutionResult> featureStatuses = new ArrayList<>();
    private PlanExecutionResult result;
    private String error;
    private String finishedAt;
    private long durationMs;
}
