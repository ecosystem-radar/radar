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

package com.ecosystem.radar.projectdraft.controller;

import com.ecosystem.radar.projectdraft.dto.ProjectDraftChangeDto;
import com.ecosystem.radar.projectdraft.dto.ProjectDraftDto;
import com.ecosystem.radar.projectdraft.dto.ProjectDraftRequest;
import com.ecosystem.radar.projectdraft.model.ProjectDraft;
import com.ecosystem.radar.projectdraft.service.ProjectDraftService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/projects/{projectId}/drafts")
@RequiredArgsConstructor
public class ProjectDraftController {

    private final ProjectDraftService service;

    @GetMapping
    public List<ProjectDraftDto> list(@PathVariable String projectId) {
        return service.list(projectId).stream().map(this::toDto).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDraftDto create(@PathVariable String projectId,
                                  @RequestBody(required = false) ProjectDraftRequest request) {
        return toDto(service.create(projectId, request == null ? null : request.getName()));
    }

    @PutMapping("/{draftId}")
    public ProjectDraftDto rename(@PathVariable String projectId,
                                  @PathVariable UUID draftId,
                                  @RequestBody ProjectDraftRequest request) {
        return toDto(service.rename(projectId, draftId, request == null ? null : request.getName()));
    }

    @GetMapping("/{draftId}/changes")
    public List<ProjectDraftChangeDto> changes(@PathVariable String projectId, @PathVariable UUID draftId) {
        return service.changes(projectId, draftId);
    }

    @DeleteMapping("/{draftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String projectId, @PathVariable UUID draftId) {
        service.delete(projectId, draftId);
    }

    @PostMapping("/{draftId}/apply")
    public java.util.Map<String, String> apply(@PathVariable String projectId, @PathVariable UUID draftId) {
        String mergeRequest = service.apply(projectId, draftId);
        return mergeRequest == null ? java.util.Map.of() : java.util.Map.of("mergeRequestUrl", mergeRequest);
    }

    private ProjectDraftDto toDto(ProjectDraft model) {
        return new ProjectDraftDto(model.getId(), model.getProjectId(), model.getName(),
                model.getFolder(), model.getCreatedAt(), model.getUpdatedAt());
    }
}
