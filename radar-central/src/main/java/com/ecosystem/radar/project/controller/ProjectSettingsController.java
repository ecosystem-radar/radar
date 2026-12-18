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

import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.dto.ProjectSettingsDto;
import com.ecosystem.radar.project.model.UpdateProjectSettingsRequest;
import com.ecosystem.radar.project.service.ProjectSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}")
@RequiredArgsConstructor
public class ProjectSettingsController {

    private final ProjectSettingsService settingsService;
    private final GitProjectService gitProjectService;

    @GetMapping("/settings")
    public ProjectSettingsDto settings(@NonNull @PathVariable String projectId) {
        return settingsService.get(projectId);
    }

    @PutMapping("/settings")
    public ProjectSettingsDto update(@NonNull @PathVariable String projectId,
                                      @NonNull @RequestBody UpdateProjectSettingsRequest request) {
        return settingsService.update(projectId, request);
    }

    @PostMapping("/checkout")
    public ProjectSettingsDto checkout(@NonNull @PathVariable String projectId) {
        return settingsService.checkout(projectId);
    }

    @PostMapping("/git-webhook")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void webhook(@NonNull @PathVariable String projectId,
                        @RequestHeader(value = "X-Gitlab-Token", required = false) @Nullable String token) {
        if (!gitProjectService.webhookMatches(projectId, token)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "Invalid webhook token");
        }
        gitProjectService.refreshAsync(projectId);
    }
}
