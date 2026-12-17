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

package com.ecosystem.radar.tests.resource.controller;

import com.ecosystem.radar.tests.resource.dto.ResourceEntryDto;
import com.ecosystem.radar.tests.resource.dto.ResourceFileDto;
import com.ecosystem.radar.tests.resource.dto.ResourceFolderRequest;
import com.ecosystem.radar.tests.resource.mapper.ResourceMapper;
import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystems.radar.resource.model.SaveResourceContentRequest;
import com.ecosystems.radar.resource.service.TestResourceService;
import java.util.List;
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
@RequestMapping("/api/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final TestResourceService service;
    private final ResourceMapper mapper;
    private final ProjectBranchWriteService branchWriter;

    @GetMapping
    public List<ResourceEntryDto> list(@RequestParam String resourceId, @RequestParam String branchId) {
        return service.list(resourceId, branchId).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/file")
    public ResourceFileDto file(@RequestParam String resourceId, @RequestParam String branchId) {
        return mapper.fromModelToDto(service.read(resourceId, branchId));
    }

    @PostMapping("/folder")
    public void createFolder(@RequestBody ResourceFolderRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        service.createFolder(request.getResourceId(), branchId);
        branchWriter.syncCurrent(branchId, "Create folder " + request.getResourceId());
    }

    @DeleteMapping("/folder")
    public void deleteFolder(@RequestParam String resourceId, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        service.deleteFolder(resourceId, branchId);
        branchWriter.syncCurrent(branchId, "Delete folder " + resourceId);
    }

    @PutMapping("/file")
    public ResourceFileDto save(@RequestBody SaveResourceContentRequest request, @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        ResourceFileDto result = mapper.fromModelToDto(
                service.save(request.getResourceId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Update resource " + request.getResourceId());
        return result;
    }
}
