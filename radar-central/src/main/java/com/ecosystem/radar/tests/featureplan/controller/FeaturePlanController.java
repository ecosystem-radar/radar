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

package com.ecosystem.radar.tests.featureplan.controller;

import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanExecutionResultDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanRunStateDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanSourceDto;
import com.ecosystem.radar.tests.featureplan.dto.FeaturePlanSummaryDto;
import com.ecosystem.radar.tests.featureplan.dto.SaveFeaturePlanRequest;
import com.ecosystem.radar.tests.featureplan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.featureplan.history.service.PlanExecutionHistoryService;
import com.ecosystem.radar.tests.featureplan.mapper.FeaturePlanMapper;
import com.ecosystem.radar.tests.featureplan.service.FeatureTemporaryPlanService;
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystems.radar.featureplan.repository.FeaturePlanRepository;
import com.ecosystems.radar.featureplan.service.FeaturePlanExecutionService;
import com.ecosystems.radar.featureplan.service.FeaturePlanService;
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
public class FeaturePlanController {

    private final FeaturePlanService service;
    private final FeaturePlanExecutionService executionService;
    private final FeatureTemporaryPlanService temporaryPlans;
    private final FeaturePlanRepository repository;
    private final FeaturePlanMapper mapper;
    private final PlanExecutionHistoryService historyService;
    private final ProjectBranchWriteService branchWriter;

    @GetMapping("/plans")
    public List<FeaturePlanSummaryDto> plans(@RequestParam String branchId) {
        return repository.list().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/source")
    public FeaturePlanSourceDto source(@RequestParam String planId, @RequestParam String branchId) {
        return new FeaturePlanSourceDto(planId, repository.source(planId));
    }

    @PutMapping("/source")
    public FeaturePlanSourceDto saveSource(@RequestBody SaveFeaturePlanRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable();
        FeaturePlanSourceDto result = new FeaturePlanSourceDto(request.getPlanId(),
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
    public FeaturePlanSourceDto createSource(@RequestBody SaveFeaturePlanRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable();
        FeaturePlanSourceDto result = new FeaturePlanSourceDto(request.getPlanId(),
                repository.create(request.getPlanId(), request.getContent()));
        branchWriter.syncCurrent("Create " + request.getPlanId());
        return result;
    }

    @PostMapping("/start-feature")
    public ResponseEntity<FeaturePlanRunStateDto> startFeature(@RequestParam String featureId,
                                                               @RequestParam String ecosystemId,
                                                               @RequestParam String branchId) {
        return ResponseEntity.ok(mapper.toDto(temporaryPlans.start(featureId, ecosystemId, branchId)));
    }

    @PostMapping("/run")
    public ResponseEntity<FeaturePlanExecutionResultDto> run(@RequestParam String planId, @RequestParam String branchId) {
        return ResponseEntity.ok(mapper.toDto(service.run(planId, branchId)));
    }

    @PostMapping("/start")
    public ResponseEntity<FeaturePlanRunStateDto> start(@RequestParam String planId, @RequestParam String branchId) {
        return ResponseEntity.ok(mapper.toDto(executionService.start(planId, branchId)));
    }

    @GetMapping("/runs")
    public List<FeaturePlanRunStateDto> runs() {
        return executionService.running().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/history")
    public List<PlanExecutionHistoryDto> history(@RequestParam String projectId, @RequestParam String branchId) {
        return historyService.list(projectId, branchId);
    }

    @GetMapping("/runs/{id}")
    public ResponseEntity<FeaturePlanRunStateDto> runState(@PathVariable String id) {
        return executionService.get(id)
                .map(state -> ResponseEntity.ok(mapper.toDto(state)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
