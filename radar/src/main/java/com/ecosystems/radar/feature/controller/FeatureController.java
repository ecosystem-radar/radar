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

package com.ecosystems.radar.feature.controller;

import com.ecosystems.radar.feature.dto.FeatureDto;
import com.ecosystems.radar.feature.dto.FeatureResultDto;
import com.ecosystems.radar.feature.dto.FeatureSourceDto;
import com.ecosystems.radar.feature.dto.FeatureSummaryDto;
import com.ecosystems.radar.feature.dto.SaveFeatureRequest;
import com.ecosystems.radar.feature.mapper.FeatureSummaryMapper;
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

    @PostMapping("/run")
    public ResponseEntity<FeatureResultDto> run(@RequestParam(required = false) String feature) {
        return ResponseEntity.ok(summaryMapper.toDto(runner.run(feature)));
    }

    @GetMapping("/features")
    public List<FeatureDto> features() {
        return runner.listFeatures().stream().map(summaryMapper::toFeatureDto).toList();
    }

    @GetMapping("/resources")
    public List<String> resources() {
        return runner.listResources();
    }

    @GetMapping("/source")
    public FeatureSourceDto source(@RequestParam String feature) {
        return summaryMapper.fromModelToDto(runner.source(feature));
    }

    @PutMapping("/source")
    public FeatureSourceDto save(@RequestBody SaveFeatureRequest request) {
        return summaryMapper.fromModelToDto(runner.save(request.getFeature(), request.getContent()));
    }

    @DeleteMapping("/source")
    public void delete(@RequestParam String feature) {
        runner.delete(feature);
    }

    @PostMapping("/source")
    public FeatureSourceDto create(@RequestBody SaveFeatureRequest request) {
        return summaryMapper.fromModelToDto(runner.create(request.getFeature(), request.getContent()));
    }

    @GetMapping("/catalog")
    public List<FeatureSummaryDto> catalog() {
        return runner.catalog().stream().map(summaryMapper::toDto).toList();
    }
}
