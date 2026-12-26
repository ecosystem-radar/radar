/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.model;

import lombok.NoArgsConstructor;
import org.springframework.lang.Nullable;
import lombok.NonNull;
import com.ecosystems.radar.plan.model.PlanExecutionResult;
import com.ecosystems.radar.plan.model.PlanItemExecutionResult;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** Persisted progress state, serialized into the plan execution history row. */
@NoArgsConstructor
@Data
public class PlanRunState {
    @NonNull
    private String id;
    @NonNull
    private String planId;
    @NonNull
    private String branchId;
    @NonNull
    private String name;
    @NonNull
    private String status;
    @NonNull
    private String startedAt;
    private int totalFeatures;
    private int completedFeatures;
    private int currentFeatureIndex = -1;
    @Nullable
    private String currentFeatureId;
    @Nullable
    private String currentEcosystemId;
    @Nullable
    private String currentGroundId;
    private List<PlanItemExecutionResult> features = new ArrayList<>();
    private List<PlanItemExecutionResult> featureStatuses = new ArrayList<>();
    private Map<String, String> variables = new LinkedHashMap<>();
    @Nullable
    private PlanExecutionResult result;
    @Nullable
    private String error;
    @Nullable
    private String finishedAt;
    private long durationMs;
}
