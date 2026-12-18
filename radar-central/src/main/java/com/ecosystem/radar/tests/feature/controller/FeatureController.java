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

import jakarta.validation.Valid;

import com.ecosystem.radar.tests.feature.dto.FeatureSourceDto;
import com.ecosystem.radar.tests.feature.dto.SaveFeatureRequest;
import com.ecosystem.radar.tests.feature.mapper.FeatureMapper;
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystems.radar.feature.model.Feature;
import com.ecosystems.radar.feature.service.TestFeatureService;
import java.util.List;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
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
    private final FeatureMapper mapper;
    private final ProjectBranchWriteService branchWriter;

    @GetMapping("/source")
    public FeatureSourceDto source(@NonNull @RequestParam String featureId, @NonNull @RequestParam String branchId) {
        return mapper.fromModelToDto(runner.source(featureId, branchId));
    }

    @PutMapping("/source")
    public FeatureSourceDto save(@NonNull @Valid @RequestBody SaveFeatureRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        FeatureSourceDto result = mapper.fromModelToDto(runner.save(request.getFeatureId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Update " + request.getFeatureId());
        return result;
    }

    @DeleteMapping("/source")
    public void delete(@NonNull @RequestParam String featureId, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        runner.delete(featureId, branchId);
        branchWriter.syncCurrent(branchId, "Delete " + featureId);
    }

    @PostMapping("/source")
    public FeatureSourceDto create(@NonNull @Valid @RequestBody SaveFeatureRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        FeatureSourceDto result = mapper.fromModelToDto(runner.create(request.getFeatureId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Create " + request.getFeatureId());
        return result;
    }

    @GetMapping("/catalog")
    public List<Feature> catalog(@NonNull @RequestParam String branchId) {
        return runner.catalog(branchId);
    }
}
