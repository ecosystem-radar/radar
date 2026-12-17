/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.facade;

import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.orchestration.model.PlanRunState;
import com.ecosystem.radar.orchestration.service.PlanExecutionService;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.history.service.PlanExecutionHistoryService;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.repository.PlanRepository;
import com.ecosystems.radar.project.ProjectBranchContext;
import java.util.List;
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
    public PlanExecutionHistoryDto start(String planId, String branchId) {
        String previous = ProjectBranchContext.get();
        ProjectBranchContext.set(branchId);
        try {
            return start(plans.load(planId), branchId);
        } finally {
            if (previous == null || previous.isBlank()) ProjectBranchContext.clear();
            else ProjectBranchContext.set(previous);
        }
    }

    @Override
    public PlanExecutionHistoryDto start(Plan plan, String branchId) {
        PlanRunState state = history.create(plan, branchId);
        UUID id = UUID.fromString(state.getId());
        executions.submit(id, plan, branchId);
        return history.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }

    @Override
    public PlanExecutionHistoryDto stop(UUID id) {
        history.requestStop(id);
        executions.submitStop(id);
        return history.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }

    @Override
    public List<PlanExecutionHistoryDto> history(String projectId, String branchId) {
        return history.list(projectId, branchId);
    }

    @Override
    public PlanExecutionHistoryDto history(UUID id) {
        return history.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }
}
