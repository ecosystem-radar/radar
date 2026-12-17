/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystem.radar.tests.plan.controller;

import com.ecosystem.radar.tests.plan.dto.PlanExecutionResultDto;
import com.ecosystem.radar.tests.plan.dto.PlanRunStateDto;
import com.ecosystem.radar.tests.plan.dto.PlanSourceDto;
import com.ecosystem.radar.tests.plan.dto.SavePlanRequest;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.history.service.PlanExecutionHistoryService;
import com.ecosystem.radar.tests.plan.mapper.PlanMapper;
import com.ecosystem.radar.tests.plan.service.FeatureTemporaryPlanService;
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.repository.PlanRepository;
import com.ecosystems.radar.plan.service.PlanExecutionService;
import com.ecosystems.radar.plan.service.PlanService;
import java.util.List;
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

    private final PlanService service;
    private final PlanExecutionService executionService;
    private final FeatureTemporaryPlanService temporaryPlans;
    private final PlanRepository repository;
    private final PlanMapper mapper;
    private final PlanExecutionHistoryService historyService;
    private final ProjectBranchWriteService branchWriter;

    @GetMapping("/plans")
    public List<Plan> plans(@RequestParam String branchId) {
        return repository.list();
    }

    @GetMapping("/source")
    public PlanSourceDto source(@RequestParam String planId, @RequestParam String branchId) {
        return new PlanSourceDto(planId, repository.source(planId));
    }

    @PutMapping("/source")
    public PlanSourceDto saveSource(@RequestBody SavePlanRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable();
        PlanSourceDto result = new PlanSourceDto(request.getPlanId(),
                repository.save(request.getPlanId(), request.getContent()));
        branchWriter.syncCurrent("Update " + request.getPlanId());
        return result;
    }

    @DeleteMapping("/source")
    public void deleteSource(@RequestParam String planId, @RequestParam String branchId) {
        branchWriter.requireWritable();
        repository.delete(planId);
        branchWriter.syncCurrent("Delete " + planId);
    }

    @PostMapping("/source")
    public PlanSourceDto createSource(@RequestBody SavePlanRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable();
        PlanSourceDto result = new PlanSourceDto(request.getPlanId(),
                repository.create(request.getPlanId(), request.getContent()));
        branchWriter.syncCurrent("Create " + request.getPlanId());
        return result;
    }

    @PostMapping("/start-feature")
    public ResponseEntity<PlanRunStateDto> startFeature(@RequestParam String featureId,
                                                               @RequestParam String ecosystemId,
                                                               @RequestParam String branchId) {
        return ResponseEntity.ok(mapper.toDto(temporaryPlans.start(featureId, ecosystemId, branchId)));
    }

    @PostMapping("/run")
    public ResponseEntity<PlanExecutionResultDto> run(@RequestParam String planId, @RequestParam String branchId) {
        return ResponseEntity.ok(mapper.toDto(service.run(planId, branchId)));
    }

    @PostMapping("/start")
    public ResponseEntity<PlanRunStateDto> start(@RequestParam String planId, @RequestParam String branchId) {
        return ResponseEntity.ok(mapper.toDto(executionService.start(planId, branchId)));
    }

    @GetMapping("/runs")
    public List<PlanRunStateDto> runs() {
        return executionService.running().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/history")
    public List<PlanExecutionHistoryDto> history(@RequestParam String projectId, @RequestParam String branchId) {
        return historyService.list(projectId, branchId);
    }

    @GetMapping("/runs/{id}")
    public ResponseEntity<PlanRunStateDto> runState(@PathVariable String id) {
        return executionService.get(id)
                .map(state -> ResponseEntity.ok(mapper.toDto(state)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
