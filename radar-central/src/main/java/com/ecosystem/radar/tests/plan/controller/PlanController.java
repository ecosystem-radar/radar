/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.controller;

import jakarta.validation.Valid;

import com.ecosystem.radar.orchestration.api.PlanExecutionFacade;
import com.ecosystem.radar.tests.plan.dto.PlanSourceDto;
import com.ecosystem.radar.tests.plan.dto.SavePlanRequest;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.service.FeatureTemporaryPlanService;
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.repository.PlanRepository;
import java.util.List;
import java.util.Map;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feature/plan")
@RequiredArgsConstructor
public class PlanController {

    private final PlanExecutionFacade executions;
    private final FeatureTemporaryPlanService temporaryPlans;
    private final PlanRepository repository;
    private final ProjectBranchWriteService branchWriter;

    @GetMapping("/plans")
    public List<Plan> plans(@NonNull @RequestParam String branchId) {
        return repository.list(branchId);
    }

    @GetMapping("/source")
    public PlanSourceDto source(@NonNull @RequestParam String planId, @NonNull @RequestParam String branchId) {
        return new PlanSourceDto(planId, repository.source(planId, branchId));
    }

    @PutMapping("/source")
    public PlanSourceDto saveSource(@NonNull @Valid @RequestBody SavePlanRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        PlanSourceDto result = new PlanSourceDto(request.getPlanId(),
                repository.save(request.getPlanId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Update " + request.getPlanId());
        return result;
    }

    @DeleteMapping("/source")
    public void deleteSource(@NonNull @RequestParam String planId, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        repository.delete(planId, branchId);
        branchWriter.syncCurrent(branchId, "Delete " + planId);
    }

    @PostMapping("/source")
    public PlanSourceDto createSource(@NonNull @Valid @RequestBody SavePlanRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        PlanSourceDto result = new PlanSourceDto(request.getPlanId(),
                repository.create(request.getPlanId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Create " + request.getPlanId());
        return result;
    }

    @PostMapping("/start-feature")
    public ResponseEntity<PlanExecutionHistoryDto> startFeature(@NonNull @RequestParam String featureId,
                                                                 @NonNull @RequestParam String ecosystemId,
                                                                 @NonNull @RequestParam String branchId,
                                                                 @RequestBody(required = false) Map<String, String> variables) {
        return ResponseEntity.ok(temporaryPlans.start(featureId, ecosystemId, branchId,
                variables == null ? Map.of() : variables));
    }

    @PostMapping("/start")
    public ResponseEntity<PlanExecutionHistoryDto> start(@NonNull @RequestParam String planId,
                                                          @NonNull @RequestParam String branchId,
                                                          @RequestBody(required = false) Map<String, String> variables) {
        return ResponseEntity.ok(executions.start(planId, branchId, variables == null ? Map.of() : variables));
    }

    @PostMapping("/stop")
    public ResponseEntity<PlanExecutionHistoryDto> stop(@NonNull @RequestParam String id) {
        return ResponseEntity.ok(executions.stop(id));
    }

    @GetMapping("/history")
    public List<PlanExecutionHistoryDto> history(@NonNull @RequestParam String projectId, @NonNull @RequestParam String branchId) {
        return executions.history(projectId, branchId);
    }

    @GetMapping("/history/{id}")
    public ResponseEntity<PlanExecutionHistoryDto> historyById(@NonNull @PathVariable String id) {
        return ResponseEntity.ok(executions.history(id));
    }
}
