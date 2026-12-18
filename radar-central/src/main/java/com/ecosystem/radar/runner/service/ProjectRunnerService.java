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

package com.ecosystem.radar.runner.service;

import lombok.NonNull;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.runner.dto.ProjectRunnerDto;
import com.ecosystem.radar.runner.entity.ProjectRunnerEntity;
import com.ecosystem.radar.runner.repository.ProjectRunnerRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectRunnerService {

    private static final Set<String> TYPES = Set.of("docker-mac", "docker-windows", "kubernetes");

    private final ProjectRunnerRepository runners;
    private final ProjectEntityRepository projects;

    @Transactional(readOnly = true)
    public List<ProjectRunnerDto> list(@NonNull String projectId) {
        project(projectId);
        return runners.findByProject_IdOrderByCreatedAtAsc(projectId).stream().map(this::dto).toList();
    }

    public ProjectRunnerDto create(@NonNull String projectId, @NonNull String name, @NonNull String type) {
        ProjectEntity project = project(projectId);
        String cleanName = name.trim();
        String cleanType = type.trim().toLowerCase(Locale.ROOT);
        if (cleanName.isBlank() || cleanName.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Runner name is required");
        }
        if (!TYPES.contains(cleanType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported runner type");
        }
        ProjectRunnerEntity runner = new ProjectRunnerEntity();
        runner.setId(UUID.randomUUID().toString());
        runner.setProject(project);
        runner.setName(cleanName);
        runner.setType(cleanType);
        runner.setStatus("PENDING");
        runner.setCreatedAt(Instant.now());
        return dto(runners.save(runner));
    }

    public void delete(@NonNull String projectId, @NonNull String runnerId) {
        ProjectRunnerEntity runner = runners.findByIdAndProject_Id(runnerId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Runner not found"));
        runners.delete(runner);
    }

    public ProjectRunnerDto register(@NonNull String name, @NonNull String type) {
        ProjectEntity project = projects.findById(com.ecosystems.radar.RadarProject.ID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "The radar-project is not available"));
        return create(project.getId(), name, type);
    }

    public ProjectRunnerDto attach(@NonNull String runnerId, @Nullable String type) {
        ProjectRunnerEntity runner = runners.findById(runnerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Runner not found"));
        if (type != null && !runner.getType().equalsIgnoreCase(type.trim())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Runner type does not match");
        }
        runner.setStatus("ATTACHED");
        runner.setAttachedAt(Instant.now());
        runner.setLastSeenAt(Instant.now());
        return dto(runners.save(runner));
    }

    public void heartbeat(@NonNull String runnerId) {
        ProjectRunnerEntity runner = runners.findById(runnerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Runner not found"));
        runner.setLastSeenAt(Instant.now());
        runners.save(runner);
    }

    private ProjectEntity project(String projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    private ProjectRunnerDto dto(ProjectRunnerEntity runner) {
        return new ProjectRunnerDto(runner.getId(), runner.getProject().getId(),
                runner.getProject().getName(), runner.getName(), runner.getType(), runner.getStatus(),
                runner.getCreatedAt(), runner.getAttachedAt(), runner.getLastSeenAt());
    }
}
