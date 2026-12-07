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

import com.ecosystem.radar.auth.service.AuthService;
import com.ecosystem.radar.project.dto.ProjectDto;
import com.ecosystem.radar.project.mapper.ProjectMapper;
import com.ecosystem.radar.project.model.AttachLocalProjectRequest;
import com.ecosystem.radar.project.model.AttachRemoteGitProjectRequest;
import com.ecosystem.radar.project.model.CreateLocalProjectRequest;
import com.ecosystem.radar.project.model.CreateRequest;
import com.ecosystem.radar.project.model.Project;
import com.ecosystem.radar.project.model.UpdateRequest;
import com.ecosystem.radar.project.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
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
import org.springframework.web.bind.annotation.RequestParam;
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
    public List<ProjectDto> findAll(@CookieValue(value = "radar_user", required = false) String userId) {
        UUID organizationId = authService.organizationId(userId);
        return service.findAllForOrganization(organizationId).stream().map(mapper::fromModelToDto).toList();
    }

    @GetMapping("/{id}")
    public ProjectDto findById(@PathVariable UUID id) {
        return mapper.fromModelToDto(service.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto create(@Valid @RequestBody CreateRequest request) {
        return mapper.fromModelToDto(service.create(request));
    }

    @PostMapping("/local")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto createLocal(@Valid @RequestBody CreateLocalProjectRequest request,
                                  @CookieValue(value = "radar_user", required = false) String userId) {
        UUID organizationId = authService.organizationId(userId);
        return mapper.fromModelToDto(service.createLocal(request, organizationId));
    }

    @PostMapping("/attach")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto attachLocal(@Valid @RequestBody AttachLocalProjectRequest request,
                                  @CookieValue(value = "radar_user", required = false) String userId) {
        UUID organizationId = authService.organizationId(userId);
        UUID user = authService.userId(userId);
        return mapper.fromModelToDto(service.attachLocal(request, organizationId, user));
    }

    @PostMapping({"/attachRemoteGitProject", "/attach-remote-git"})
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto attachRemoteGitProject(@Valid @RequestBody AttachRemoteGitProjectRequest request,
                                             @CookieValue(value = "radar_user", required = false) String userId) {
        UUID organizationId = authService.organizationId(userId);
        UUID user = authService.userId(userId);
        return mapper.fromModelToDto(service.attachRemoteGitProject(request, organizationId, user));
    }

    @PutMapping("/{id}")
    public ProjectDto update(@PathVariable UUID id, @Valid @RequestBody UpdateRequest request) {
        return mapper.fromModelToDto(service.update(id, request));
    }

    @DeleteMapping("/detach")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void detach(@RequestParam String name,
                       @CookieValue(value = "radar_user", required = false) String userId) {
        service.detachByName(name, authService.organizationId(userId), authService.userId(userId));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
