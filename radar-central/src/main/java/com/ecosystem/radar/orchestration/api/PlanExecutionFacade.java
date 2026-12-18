/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.api;

import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystems.radar.plan.model.Plan;
import java.util.List;

/** Public orchestration contract; all plan starts and stops go through this facade. */
public interface PlanExecutionFacade {

    PlanExecutionHistoryDto start(String planId, String branchId);

    PlanExecutionHistoryDto start(Plan plan, String branchId);

    PlanExecutionHistoryDto stop(String id);

    List<PlanExecutionHistoryDto> history(String projectId, String branchId);

    PlanExecutionHistoryDto history(String id);
}
