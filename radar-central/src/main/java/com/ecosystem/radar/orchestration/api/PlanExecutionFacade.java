/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.api;

import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import java.util.Map;
import com.ecosystems.radar.plan.model.Plan;
import java.util.List;

/** Public orchestration contract; all plan starts and stops go through this facade. */
public interface PlanExecutionFacade {

    default PlanExecutionHistoryDto start(String planId, String branchId) {
        return start(planId, branchId, Map.of());
    }

    PlanExecutionHistoryDto start(String planId, String branchId, Map<String, String> variables);

    default PlanExecutionHistoryDto start(Plan plan, String branchId) {
        return start(plan, branchId, Map.of());
    }

    PlanExecutionHistoryDto start(Plan plan, String branchId, Map<String, String> variables);

    PlanExecutionHistoryDto stop(String id);

    List<PlanExecutionHistoryDto> history(String projectId, String branchId);

    PlanExecutionHistoryDto history(String id);
}
