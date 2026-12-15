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

package com.ecosystem.radar.ecosystem.controller;

import com.ecosystem.radar.ecosystem.dto.ResourceEntryDto;
import com.ecosystem.radar.ecosystem.dto.ResourceFileDto;
import com.ecosystem.radar.ecosystem.dto.EcosystemSourceDto;
import com.ecosystem.radar.ecosystem.dto.EcosystemSummaryDto;
import com.ecosystem.radar.ecosystem.dto.SaveEcosystemResourceRequest;
import com.ecosystem.radar.ecosystem.dto.SaveEcosystemSourceRequest;
import com.ecosystem.radar.ecosystem.mapper.EcosystemMapper;
import com.ecosystems.ecosystem.repository.EcosystemRepository;
import com.ecosystems.ecosystem.service.EcosystemService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;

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
    private final EcosystemRepository ecosystemRepository;
    private final EcosystemMapper mapper;
    private final ObjectMapper json;

    @GetMapping
    public List<EcosystemSummaryDto> list() {
        return ecosystemRepository.list().stream().map(item -> {
            try {
                JsonNode document = json.readTree(ecosystemRepository.source(item.getName(), item.getProjectId()));
                Map<String, Long> tags = new LinkedHashMap<>();
                document.fields().forEachRemaining(entry -> {
                    if (entry.getValue().isArray()) tags.put(entry.getKey(), (long) entry.getValue().size());
                });
                return new EcosystemSummaryDto(item.getProjectId(), item.getName(), tags);
            } catch (Exception error) {
                throw new IllegalStateException("cannot read ecosystem " + item.getName(), error);
            }
        }).toList();
    }

    @GetMapping("/{ecosystem}/definition")
    public JsonNode definition(@PathVariable String ecosystem) {
        try {
            return json.readTree(ecosystemService.source(ecosystem));
        } catch (Exception error) {
            throw new IllegalStateException("cannot read ecosystem definition " + ecosystem, error);
        }
    }

    @GetMapping("/{ecosystem}/source")
    public EcosystemSourceDto source(@PathVariable String ecosystem,
                                     @RequestParam(required = false) String projectId) {
        String owner = projectId == null || projectId.isBlank()
                ? ecosystemService.projectId(ecosystem) : projectId;
        return new EcosystemSourceDto(owner, ecosystem, ecosystemService.source(ecosystem, projectId));
    }

    @PutMapping("/{ecosystem}/source")
    public EcosystemSourceDto save(@PathVariable String ecosystem,
                                   @RequestBody SaveEcosystemSourceRequest request) {
        String owner = request.getProjectId() == null || request.getProjectId().isBlank()
                ? ecosystemService.projectId(ecosystem) : request.getProjectId();
        return new EcosystemSourceDto(owner, ecosystem,
                ecosystemService.saveSource(ecosystem, request.getContent(), request.getProjectId()));
    }

    @DeleteMapping("/source")
    public void delete(@RequestParam String ecosystem) {
        ecosystemService.delete(ecosystem);
    }

    @GetMapping("/{ecosystem}/resources")
    public List<ResourceEntryDto> resources(@PathVariable String ecosystem, @RequestParam(required = false) String projectId) {
        return ecosystemService.resources(ecosystem, projectId).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/{ecosystem}/resource")
    public ResourceFileDto resource(@PathVariable String ecosystem, @RequestParam String path, @RequestParam(required = false) String projectId) {
        return mapper.fromModelToDto(ecosystemService.resource(ecosystem, path, projectId));
    }

    @PostMapping("/{ecosystem}/resources")
    public Map<String, String> saveResource(@PathVariable String ecosystem,
                                             @RequestBody SaveEcosystemResourceRequest request) {
        String path = ecosystemService.saveResource(ecosystem, request.getPath(), request.getContent(), request.getProjectId());
        return Map.of("ecosystem", ecosystem, "path", path);
    }

    @PostMapping("/{ecosystem}/resources/folder")
    public void createResourceFolder(@PathVariable String ecosystem,
                                     @RequestBody SaveEcosystemResourceRequest request) {
        ecosystemService.createResourceFolder(ecosystem, request.getPath(), request.getProjectId());
    }

    @DeleteMapping("/{ecosystem}/resources/folder")
    public void deleteResourceFolder(@PathVariable String ecosystem, @RequestParam String path, @RequestParam(required = false) String projectId) {
        ecosystemService.deleteResourceFolder(ecosystem, path, projectId);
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
                ? ecosystemService.projectId(ecosystem) : projectId;
        return new EcosystemSourceDto(owner, ecosystem, ecosystemService.source(ecosystem, projectId));
    }

    @PutMapping("/source")
    public EcosystemSourceDto saveQuery(@RequestBody SaveEcosystemSourceRequest request) {
        String owner = request.getProjectId() == null || request.getProjectId().isBlank()
                ? ecosystemService.projectId(request.getName()) : request.getProjectId();
        return new EcosystemSourceDto(owner, request.getName(),
                ecosystemService.saveSource(request.getName(), request.getContent(), request.getProjectId()));
    }
}
