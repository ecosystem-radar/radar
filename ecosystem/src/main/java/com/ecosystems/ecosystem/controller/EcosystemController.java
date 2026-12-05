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

package com.ecosystems.ecosystem.controller;

import com.ecosystems.ecosystem.dto.EcosystemDefinitionDto;
import com.ecosystems.ecosystem.dto.ResourceEntryDto;
import com.ecosystems.ecosystem.dto.ResourceFileDto;
import com.ecosystems.ecosystem.dto.EcosystemSourceDto;
import com.ecosystems.ecosystem.dto.EcosystemSummaryDto;
import com.ecosystems.ecosystem.dto.SaveEcosystemResourceRequest;
import com.ecosystems.ecosystem.dto.SaveEcosystemSourceRequest;
import com.ecosystems.ecosystem.mapper.EcosystemMapper;
import com.ecosystems.ecosystem.service.EcosystemService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequestMapping("/api/ecosystems")
@RequiredArgsConstructor
public class EcosystemController {

    private final EcosystemService ecosystemService;
    private final EcosystemMapper mapper;

    @GetMapping
    public List<EcosystemSummaryDto> list() {
        return ecosystemService.list().stream().map(mapper::fromModelToSummaryDto).toList();
    }

    @GetMapping("/{ecosystem}/definition")
    public EcosystemDefinitionDto definition(@PathVariable String ecosystem) {
        return mapper.fromModelToDefinitionDto(ecosystemService.get(ecosystem));
    }

    @GetMapping("/{ecosystem}/source")
    public EcosystemSourceDto source(@PathVariable String ecosystem,
                                     @RequestParam(required = false) String projectId) {
        String owner = projectId == null || projectId.isBlank()
                ? ecosystemService.get(ecosystem).getProjectId() : projectId;
        return new EcosystemSourceDto(owner, ecosystem, ecosystemService.source(ecosystem, projectId));
    }

    @PutMapping("/{ecosystem}/source")
    public EcosystemSourceDto save(@PathVariable String ecosystem,
                                   @RequestBody SaveEcosystemSourceRequest request) {
        String owner = request.getProjectId() == null || request.getProjectId().isBlank()
                ? ecosystemService.get(ecosystem).getProjectId() : request.getProjectId();
        return new EcosystemSourceDto(owner, ecosystem,
                ecosystemService.saveSource(ecosystem, request.getContent(), request.getProjectId()));
    }

    @DeleteMapping("/source")
    public void delete(@RequestParam String ecosystem) {
        ecosystemService.delete(ecosystem);
    }

    @GetMapping("/{ecosystem}/resources")
    public List<ResourceEntryDto> resources(@PathVariable String ecosystem) {
        return ecosystemService.resources(ecosystem).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/{ecosystem}/resource")
    public ResourceFileDto resource(@PathVariable String ecosystem, @RequestParam String path) {
        return mapper.fromModelToDto(ecosystemService.resource(ecosystem, path));
    }

    @PostMapping("/{ecosystem}/resources")
    public Map<String, String> saveResource(@PathVariable String ecosystem,
                                             @RequestBody SaveEcosystemResourceRequest request) {
        String path = ecosystemService.saveResource(ecosystem, request.getPath(), request.getContent());
        return Map.of("ecosystem", ecosystem, "path", path);
    }

    @PostMapping("/source")
    public EcosystemSourceDto create(@RequestBody SaveEcosystemSourceRequest request) {
        String content = ecosystemService.create(request.getName(), request.getContent(), request.getProjectId());
        return new EcosystemSourceDto(request.getProjectId(), request.getName(), content);
    }

    @GetMapping("/source")
    public EcosystemSourceDto sourceQuery(@RequestParam String ecosystem,
                                          @RequestParam(required = false) String projectId) {
        String owner = projectId == null || projectId.isBlank()
                ? ecosystemService.get(ecosystem).getProjectId() : projectId;
        return new EcosystemSourceDto(owner, ecosystem, ecosystemService.source(ecosystem, projectId));
    }

    @PutMapping("/source")
    public EcosystemSourceDto saveQuery(@RequestBody SaveEcosystemSourceRequest request) {
        String owner = request.getProjectId() == null || request.getProjectId().isBlank()
                ? ecosystemService.get(request.getName()).getProjectId() : request.getProjectId();
        return new EcosystemSourceDto(owner, request.getName(),
                ecosystemService.saveSource(request.getName(), request.getContent(), request.getProjectId()));
    }
}
