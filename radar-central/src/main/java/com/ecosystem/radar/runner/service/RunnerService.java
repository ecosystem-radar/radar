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

import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.runner.dto.RunnerDto;
import com.ecosystem.radar.runner.dto.RunnerProjectDto;
import com.ecosystem.radar.runner.entity.RunnerEntity;
import com.ecosystem.radar.runner.repository.RunnerRepository;
import com.ecosystems.radar.RadarProject;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class RunnerService {

    private static final Set<String> TYPES = Set.of("docker-mac", "docker-windows", "kubernetes");

    private final RunnerRepository runners;
    private final ProjectEntityRepository projects;

    @Transactional(readOnly = true)
    public List<RunnerDto> list() {
        return runners.findAllByOrderByCreatedAtAsc().stream().map(this::dto).toList();
    }

    public RunnerDto create(@NonNull String name, @NonNull String type) {
        String cleanName = cleanName(name);
        String cleanType = cleanType(type);
        RunnerEntity runner = new RunnerEntity();
        runner.setId(UUID.randomUUID().toString());
        runner.setName(cleanName);
        runner.setType(cleanType);
        runner.setStatus("PENDING");
        runner.setDefaultRunner(runners.count() == 0);
        runner.setCreatedAt(Instant.now());
        return dto(runners.save(runner));
    }

    public RunnerDto register(@NonNull String name, @NonNull String type) {
        RunnerDto created = create(name, type);
        RunnerEntity runner = require(created.getId());
        ProjectEntity radarProject = projects.findById(RadarProject.ID).orElse(null);
        if (radarProject != null) {
            radarProject.setRunner(runner);
            projects.save(radarProject);
        }
        return dto(runner);
    }

    public RunnerDto updateDefault(@NonNull String runnerId, boolean defaultRunner) {
        RunnerEntity runner = require(runnerId);
        if (defaultRunner) {
            for (RunnerEntity current : runners.findByDefaultRunnerTrue()) {
                if (!current.getId().equals(runnerId)) {
                    current.setDefaultRunner(false);
                    runners.save(current);
                }
            }
            runner.setDefaultRunner(true);
        } else {
            runner.setDefaultRunner(false);
        }
        return dto(runners.save(runner));
    }

    public void delete(@NonNull String runnerId) {
        RunnerEntity runner = require(runnerId);
        for (ProjectEntity project : projects.findByRunner_IdOrderByNameAsc(runnerId)) {
            project.setRunner(null);
            projects.save(project);
        }
        runners.delete(runner);
    }

    public RunnerDto attach(@NonNull String runnerId, @Nullable String type) {
        RunnerEntity runner = require(runnerId);
        if (type != null && !type.isBlank() && !runner.getType().equalsIgnoreCase(type.trim())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Runner type does not match");
        }
        runner.setStatus("ATTACHED");
        runner.setAttachedAt(Instant.now());
        runner.setLastSeenAt(Instant.now());
        return dto(runners.save(runner));
    }

    public void heartbeat(@NonNull String runnerId) {
        RunnerEntity runner = require(runnerId);
        runner.setLastSeenAt(Instant.now());
        runners.save(runner);
    }

    private RunnerEntity require(String runnerId) {
        return runners.findById(runnerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Runner not found"));
    }

    private String cleanName(String name) {
        String clean = name.trim();
        if (clean.isBlank() || clean.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Runner name is required");
        }
        return clean;
    }

    private String cleanType(String type) {
        String clean = type.trim().toLowerCase(Locale.ROOT);
        if (!TYPES.contains(clean)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported runner type");
        }
        return clean;
    }

    private RunnerDto dto(RunnerEntity runner) {
        List<RunnerProjectDto> assigned = projects.findByRunner_IdOrderByNameAsc(runner.getId()).stream()
                .map(project -> new RunnerProjectDto(project.getId(), project.getName()))
                .toList();
        return new RunnerDto(runner.getId(), runner.getName(), runner.getType(), runner.getStatus(),
                runner.isDefaultRunner(), runner.getCreatedAt(), runner.getAttachedAt(),
                runner.getLastSeenAt(), assigned);
    }
}
