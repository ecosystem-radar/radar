/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.facade;

import lombok.NonNull;
import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.orchestration.model.PlanRunState;
import com.ecosystem.radar.orchestration.service.PlanExecutionService;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.history.service.PlanExecutionHistoryService;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.repository.PlanRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** External API implementation: create history first, then enqueue the run. */
@Service
@RequiredArgsConstructor
public class PublicFacadeService implements PlanExecutionFacade {

    private final PlanRepository plans;
    private final PlanExecutionHistoryService history;
    private final PlanExecutionService executions;

    @Override
    public PlanExecutionHistoryDto start(@NonNull String planId, @NonNull String branchId,
                                        @NonNull Map<String, String> variables) {
        return start(plans.load(planId, branchId), branchId, variables);
    }

    @Override
    public PlanExecutionHistoryDto start(@NonNull Plan plan, @NonNull String branchId,
                                        @NonNull Map<String, String> variables) {
        PlanRunState state = history.create(plan, branchId, variables);
        String id = UUID.fromString(state.getId()).toString();
        executions.submit(id, plan, branchId, variables);
        return history.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }

    @Override
    public PlanExecutionHistoryDto stop(@NonNull String id) {
        history.requestStop(id);
        executions.submitStop(id);
        return history.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }

    @Override
    public List<PlanExecutionHistoryDto> history(@NonNull String projectId, @NonNull String branchId) {
        return history.list(projectId, branchId);
    }

    @Override
    public PlanExecutionHistoryDto history(@NonNull String id) {
        return history.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }
}
