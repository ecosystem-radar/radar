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

package com.ecosystem.radar.project.controller;

import org.springframework.lang.Nullable;

import lombok.NonNull;

import com.ecosystem.radar.auth.service.AuthService;
import com.ecosystem.radar.project.dto.ProjectDto;
import com.ecosystem.radar.project.mapper.ProjectMapper;
import com.ecosystem.radar.project.model.AttachRemoteGitProjectRequest;
import com.ecosystem.radar.project.model.CreateRequest;
import com.ecosystem.radar.project.model.Project;
import com.ecosystem.radar.project.model.UpdateRequest;
import com.ecosystem.radar.project.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService service;
    private final ProjectMapper mapper;
    private final AuthService authService;

    @GetMapping
    public List<ProjectDto> findAll(@CookieValue(value = "radar_user", required = false) @Nullable String userId) {
        if (userId == null) {
            return service.findAll().stream().map(mapper::fromModelToDto).toList();
        }
        String organizationId = authService.organizationId(userId);
        return service.findAllForOrganization(organizationId).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/{id}")
    public ProjectDto findById(@NonNull @PathVariable String id) {
        return mapper.fromModelToDto(service.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto create(@Valid @NonNull @RequestBody CreateRequest request,
                             @CookieValue(value = "radar_user", required = false) @Nullable String userId) {
        if (request.getOrganizationId() == null) {
            request.setOrganizationId(authService.organizationId(userId));
        }
        return mapper.fromModelToDto(service.create(request));
    }

    @PostMapping({"/attachRemoteGitProject", "/attach-remote-git"})
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto attachRemoteGitProject(@Valid @NonNull @RequestBody AttachRemoteGitProjectRequest request,
                                             @CookieValue(value = "radar_user", required = false) @Nullable String userId) {
        String organizationId = authService.organizationId(userId);
        return mapper.fromModelToDto(service.attachRemoteGitProject(request, organizationId));
    }

    @PutMapping("/{id}")
    public ProjectDto update(@NonNull @PathVariable String id, @Valid @NonNull @RequestBody UpdateRequest request) {
        return mapper.fromModelToDto(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@NonNull @PathVariable String id) {
        service.delete(id);
    }
}
