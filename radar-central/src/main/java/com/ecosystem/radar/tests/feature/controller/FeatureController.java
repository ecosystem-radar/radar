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

package com.ecosystem.radar.tests.feature.controller;

import com.ecosystem.radar.tests.feature.dto.FeatureDto;
import com.ecosystem.radar.tests.feature.dto.FeatureResultDto;
import com.ecosystem.radar.tests.feature.dto.FeatureRunStateDto;
import com.ecosystem.radar.tests.feature.dto.FeatureStepStateDto;
import com.ecosystem.radar.tests.feature.dto.FeatureSourceDto;
import com.ecosystem.radar.tests.feature.dto.FeatureSummaryDto;
import com.ecosystem.radar.tests.feature.dto.SaveFeatureRequest;
import com.ecosystem.radar.tests.feature.mapper.FeatureSummaryMapper;
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystems.radar.feature.model.FeatureRunState;
import com.ecosystems.radar.feature.service.FeatureRunRegistry;
import com.ecosystems.radar.feature.service.TestFeatureService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feature")
@RequiredArgsConstructor
public class FeatureController {

    private final TestFeatureService runner;
    private final FeatureSummaryMapper summaryMapper;
    private final FeatureRunRegistry runs;
    private final ProjectBranchWriteService branchWriter;

    @PostMapping("/run")
    public ResponseEntity<FeatureResultDto> run(@RequestParam String featureId, @RequestParam String branchId) {
        return ResponseEntity.ok(summaryMapper.toDto(runner.run(featureId)));
    }

    @GetMapping("/runs")
    public List<FeatureRunStateDto> runs() {
        return runs.running().stream().map(this::toDto).toList();
    }

    @GetMapping("/runs/{id}")
    public ResponseEntity<FeatureRunStateDto> runState(@org.springframework.web.bind.annotation.PathVariable String id) {
        return runs.get(id)
                .map(state -> ResponseEntity.ok(toDto(state)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/features")
    public List<FeatureDto> features(@RequestParam String branchId) {
        return runner.listFeatures().stream().map(summaryMapper::toFeatureDto).toList();
    }

    @GetMapping("/source")
    public FeatureSourceDto source(@RequestParam String featureId, @RequestParam String branchId) {
        return summaryMapper.fromModelToDto(runner.source(featureId));
    }

    @PutMapping("/source")
    public FeatureSourceDto save(@RequestBody SaveFeatureRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable();
        FeatureSourceDto result = summaryMapper.fromModelToDto(runner.save(request.getFeatureId(), request.getContent()));
        branchWriter.syncCurrent("Update " + request.getFeatureId());
        return result;
    }

    @DeleteMapping("/source")
    public void delete(@RequestParam String featureId, @RequestParam String branchId) {
        branchWriter.requireWritable();
        runner.delete(featureId);
        branchWriter.syncCurrent("Delete " + featureId);
    }

    @PostMapping("/source")
    public FeatureSourceDto create(@RequestBody SaveFeatureRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable();
        FeatureSourceDto result = summaryMapper.fromModelToDto(runner.create(request.getFeatureId(), request.getContent()));
        branchWriter.syncCurrent("Create " + request.getFeatureId());
        return result;
    }

    @GetMapping("/catalog")
    public List<FeatureSummaryDto> catalog(@RequestParam String branchId) {
        return runner.catalog().stream().map(summaryMapper::toDto).toList();
    }

    private FeatureRunStateDto toDto(FeatureRunState state) {
        return new FeatureRunStateDto(state.getId(), state.getFeatureId(), state.getStatus(),
                state.getStartedAt(), state.getCurrentScenario(), state.getCurrentStep(),
                state.getTotalScenarios(), state.getCompletedScenarios(), state.getError(),
                state.getSteps().stream()
                        .map(step -> new FeatureStepStateDto(step.getScenario(), step.getKeyword(),
                                step.getText(), step.getStatus(), step.getError()))
                        .toList());
    }
}
