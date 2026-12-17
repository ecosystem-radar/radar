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
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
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
    private final ProjectBranchWriteService branchWriter;

    @GetMapping
    public List<EcosystemSummaryDto> list(@RequestParam String branchId) {
        return ecosystemRepository.list(branchId).stream().map(item -> {
            try {
                JsonNode document = json.readTree(ecosystemRepository.source(item.getEcosystemId(), branchId));
                Map<String, Long> tags = new LinkedHashMap<>();
                document.fields().forEachRemaining(entry -> {
                    if (entry.getValue().isArray()) tags.put(entry.getKey(), (long) entry.getValue().size());
                });
                return new EcosystemSummaryDto(item.getEcosystemId(), item.getName(), tags);
            } catch (Exception error) {
                throw new IllegalStateException("cannot read ecosystem " + item.getName(), error);
            }
        }).toList();
    }

    @GetMapping("/source")
    public EcosystemSourceDto source(@RequestParam String ecosystemId, @RequestParam String branchId) {
        return new EcosystemSourceDto(ecosystemId, ecosystemName(ecosystemId), ecosystemService.source(ecosystemId, branchId));
    }

    @PutMapping("/source")
    public EcosystemSourceDto save(@RequestBody SaveEcosystemSourceRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        EcosystemSourceDto result = new EcosystemSourceDto(request.getEcosystemId(), ecosystemName(request.getEcosystemId()),
                ecosystemService.saveSource(request.getEcosystemId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Update " + request.getEcosystemId());
        return result;
    }

    @PostMapping("/source")
    public EcosystemSourceDto create(@RequestBody SaveEcosystemSourceRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        EcosystemSourceDto result = new EcosystemSourceDto(request.getEcosystemId(), ecosystemName(request.getEcosystemId()),
                ecosystemService.create(request.getEcosystemId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Create " + request.getEcosystemId());
        return result;
    }

    @GetMapping("/resources")
    public List<ResourceEntryDto> resources(@RequestParam String resourceId, @RequestParam String branchId) {
        return ecosystemService.resources(resourceId, branchId).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/resource")
    public ResourceFileDto resource(@RequestParam String resourceId, @RequestParam String branchId) {
        return mapper.fromModelToDto(ecosystemService.resource(resourceId, branchId));
    }

    @PostMapping("/resources")
    public Map<String, String> saveResource(@RequestBody SaveEcosystemResourceRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        String path = ecosystemService.saveResource(request.getResourceId(), request.getContent(), branchId);
        branchWriter.syncCurrent(branchId, "Update ecosystem resource " + request.getResourceId());
        return Map.of("resourceId", request.getResourceId(), "path", path);
    }

    @PostMapping("/resources/folder")
    public void createResourceFolder(@RequestBody SaveEcosystemResourceRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        ecosystemService.createResourceFolder(request.getResourceId(), branchId);
        branchWriter.syncCurrent(branchId, "Create ecosystem folder " + request.getResourceId());
    }

    @DeleteMapping("/resources/folder")
    public void deleteResourceFolder(@RequestParam String resourceId, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        ecosystemService.deleteResourceFolder(resourceId, branchId);
        branchWriter.syncCurrent(branchId, "Delete ecosystem folder " + resourceId);
    }

    private static String ecosystemName(String ecosystemId) {
        int slash = ecosystemId.lastIndexOf('/');
        if (slash <= 0 || slash == ecosystemId.length() - 1) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "invalid ecosystemId");
        }
        String name = ecosystemId.substring(slash + 1);
        return name.endsWith(".json") ? name.substring(0, name.length() - 5) : name;
    }
}
