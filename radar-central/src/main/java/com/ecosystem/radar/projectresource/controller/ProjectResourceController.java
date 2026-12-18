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

package com.ecosystem.radar.projectresource.controller;

import jakarta.validation.Valid;

import lombok.NonNull;

import com.ecosystem.radar.projectbranch.service.ProjectBranchWriteService;
import com.ecosystem.radar.projectresource.dto.ProjectResourceDto;
import com.ecosystem.radar.projectresource.dto.ProjectResourceFileDto;
import com.ecosystem.radar.projectresource.dto.ProjectResourceFolderRequest;
import com.ecosystem.radar.projectresource.dto.RenameProjectFolderRequest;
import com.ecosystem.radar.projectresource.mapper.ProjectResourceMapper;
import com.ecosystems.radar.projectresource.model.SaveProjectResourceRequest;
import com.ecosystems.radar.projectresource.service.ProjectResourceService;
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
@RequestMapping("/api/project-resources")
@RequiredArgsConstructor
public class ProjectResourceController {

    private final ProjectResourceService service;
    private final ProjectResourceMapper mapper;
    private final ProjectBranchWriteService branchWriter;

    @GetMapping
    public List<ProjectResourceDto> list(@NonNull @RequestParam String resourceId, @NonNull @RequestParam String branchId) {
        return service.list(resourceId, branchId).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/folders")
    public List<String> folders(@NonNull @RequestParam String resourceId, @NonNull @RequestParam String branchId) {
        return service.listFolders(resourceId, branchId);
    }

    @GetMapping("/file")
    public ProjectResourceFileDto file(@NonNull @RequestParam String resourceId, @NonNull @RequestParam String branchId) {
        return mapper.fromModelToDto(service.read(resourceId, branchId));
    }

    @PutMapping("/folder")
    public void renameFolder(@NonNull @Valid @RequestBody RenameProjectFolderRequest request,
                             @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        service.renameFolder(request.getResourceId(), request.getName(), branchId);
        branchWriter.syncCurrent(branchId, "Rename folder " + request.getResourceId());
    }

    @PostMapping("/folder")
    public void createFolder(@NonNull @Valid @RequestBody ProjectResourceFolderRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        service.createFolder(request.getResourceId(), branchId);
        branchWriter.syncCurrent(branchId, "Create folder " + request.getResourceId());
    }

    @DeleteMapping("/folder")
    public void deleteFolder(@NonNull @RequestParam String resourceId, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        service.deleteFolder(resourceId, branchId);
        branchWriter.syncCurrent(branchId, "Delete folder " + resourceId);
    }

    @PostMapping("/file")
    public ProjectResourceFileDto create(@NonNull @Valid @RequestBody SaveProjectResourceRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        ProjectResourceFileDto result = mapper.fromModelToDto(
                service.createFile(request.getResourceId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Create resource " + request.getResourceId());
        return result;
    }

    @PutMapping("/file")
    public ProjectResourceFileDto save(@NonNull @Valid @RequestBody SaveProjectResourceRequest request, @NonNull @RequestParam String branchId) {
        branchWriter.requireWritable(branchId);
        ProjectResourceFileDto result = mapper.fromModelToDto(
                service.save(request.getResourceId(), request.getContent(), branchId));
        branchWriter.syncCurrent(branchId, "Update resource " + request.getResourceId());
        return result;
    }
}
