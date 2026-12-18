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

package com.ecosystem.radar.runner.controller;

import lombok.NonNull;

import com.ecosystem.radar.runner.dto.ProjectRunnerDto;
import com.ecosystem.radar.runner.service.ProjectRunnerService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ProjectRunnerController {

    private final ProjectRunnerService service;

    @GetMapping("/projects/{projectId}/runners")
    public List<ProjectRunnerDto> list(@NonNull @PathVariable String projectId) {
        return service.list(projectId);
    }

    @PostMapping("/projects/{projectId}/runners")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectRunnerDto create(@NonNull @PathVariable String projectId,
                                   @NonNull @RequestBody Map<String, String> body) {
        return service.create(projectId, body.get("name"), body.get("type"));
    }

    @DeleteMapping("/projects/{projectId}/runners/{runnerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@NonNull @PathVariable String projectId, @NonNull @PathVariable String runnerId) {
        service.delete(projectId, runnerId);
    }

    @PostMapping("/runners/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectRunnerDto register(@NonNull @RequestBody Map<String, String> body) {
        return service.register(body.get("name"), body.get("type"));
    }

    @PostMapping("/runners/attach")
    public ProjectRunnerDto attach(@NonNull @RequestBody Map<String, String> body) {
        try {
            return service.attach(body.get("id"), body.get("type"));
        } catch (IllegalArgumentException error) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid runner id");
        }
    }

    @PostMapping("/runners/{runnerId}/heartbeat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void heartbeat(@NonNull @PathVariable String runnerId) {
        service.heartbeat(runnerId);
    }
}
