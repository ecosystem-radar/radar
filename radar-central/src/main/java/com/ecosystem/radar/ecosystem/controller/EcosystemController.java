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
                JsonNode document = json.readTree(ecosystemRepository.source(item.getProjectId() + "/" + item.getName()));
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

    @GetMapping("/{ecosystem}/source")
    public EcosystemSourceDto source(@PathVariable String ecosystem, @RequestParam String projectId) {
        return new EcosystemSourceDto(projectId, ecosystem, ecosystemService.source(ecosystemId(projectId, ecosystem)));
    }

    @PutMapping("/{ecosystem}/source")
    public EcosystemSourceDto save(@PathVariable String ecosystem,
                                   @RequestBody SaveEcosystemSourceRequest request) {
        return new EcosystemSourceDto(request.getProjectId(), ecosystem,
                ecosystemService.saveSource(ecosystemId(request.getProjectId(), ecosystem), request.getContent()));
    }

    @GetMapping("/{ecosystem}/resources")
    public List<ResourceEntryDto> resources(@PathVariable String ecosystem, @RequestParam String projectId) {
        return ecosystemService.resources(ecosystemId(projectId, ecosystem)).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/{ecosystem}/resource")
    public ResourceFileDto resource(@PathVariable String ecosystem, @RequestParam String path, @RequestParam String projectId) {
        return mapper.fromModelToDto(ecosystemService.resource(ecosystemId(projectId, ecosystem), path));
    }

    @PostMapping("/{ecosystem}/resources")
    public Map<String, String> saveResource(@PathVariable String ecosystem,
                                             @RequestBody SaveEcosystemResourceRequest request) {
        String path = ecosystemService.saveResource(ecosystemId(request.getProjectId(), ecosystem), request.getPath(), request.getContent());
        return Map.of("ecosystem", ecosystem, "path", path);
    }

    @PostMapping("/{ecosystem}/resources/folder")
    public void createResourceFolder(@PathVariable String ecosystem,
                                     @RequestBody SaveEcosystemResourceRequest request) {
        ecosystemService.createResourceFolder(ecosystemId(request.getProjectId(), ecosystem), request.getPath());
    }

    @DeleteMapping("/{ecosystem}/resources/folder")
    public void deleteResourceFolder(@PathVariable String ecosystem, @RequestParam String path, @RequestParam String projectId) {
        ecosystemService.deleteResourceFolder(ecosystemId(projectId, ecosystem), path);
    }

    @PostMapping("/source")
    public EcosystemSourceDto create(@RequestBody SaveEcosystemSourceRequest request) {
        String content = ecosystemService.create(ecosystemId(request.getProjectId(), request.getName()), request.getContent());
        return new EcosystemSourceDto(request.getProjectId(), request.getName(), content);
    }

    @GetMapping("/source")
    public EcosystemSourceDto sourceQuery(@RequestParam String ecosystem, @RequestParam String projectId) {
        return new EcosystemSourceDto(projectId, ecosystem, ecosystemService.source(ecosystemId(projectId, ecosystem)));
    }

    @PutMapping("/source")
    public EcosystemSourceDto saveQuery(@RequestBody SaveEcosystemSourceRequest request) {
        return new EcosystemSourceDto(request.getProjectId(), request.getName(),
                ecosystemService.saveSource(ecosystemId(request.getProjectId(), request.getName()), request.getContent()));
    }

    private static String ecosystemId(String projectId, String ecosystem) {
        if (projectId == null || projectId.isBlank() || ecosystem == null || ecosystem.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "projectId and ecosystem are required");
        }
        return projectId + "/" + ecosystem;
    }
}
