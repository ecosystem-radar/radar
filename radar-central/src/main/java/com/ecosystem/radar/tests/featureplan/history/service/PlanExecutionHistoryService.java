/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.featureplan.history.service;

import com.ecosystem.radar.tests.featureplan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.featureplan.history.entity.PlanExecutionHistoryEntity;
import com.ecosystem.radar.tests.featureplan.history.repository.PlanExecutionHistoryRepository;
import com.ecosystems.radar.featureplan.model.FeaturePlanRunState;
import com.ecosystems.radar.featureplan.service.PlanExecutionListener;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PlanExecutionHistoryService implements PlanExecutionListener {

    private final PlanExecutionHistoryRepository repository;
    private final ObjectMapper json;

    @Override
    public void started(FeaturePlanRunState state) {
        persist(state, true);
    }

    @Override
    public void updated(FeaturePlanRunState state) {
        persist(state, false);
    }

    private void persist(FeaturePlanRunState state, boolean start) {
        try {
            if (temporary(state.getPlanPath())) {
                if (start) {
                    repository.deleteTemporaryExcept(state.getPlanPath());
                } else {
                    repository.updateForRun(state.getPlanPath(), state.getId(), state.getStatus(),
                            instant(state.getStartedAt(), Instant.now()),
                            state.getFinishedAt() == null ? null : instant(state.getFinishedAt(), null),
                            state.getDurationMs(), json.writeValueAsString(state), Instant.now());
                    return;
                }
            }
            repository.upsert(UUID.randomUUID(), state.getPlanPath(), project(state.getPlanPath()),
                    state.getName() == null ? state.getPlanPath() : state.getName(), state.getStatus(),
                    instant(state.getStartedAt(), Instant.now()),
                    state.getFinishedAt() == null ? null : instant(state.getFinishedAt(), null),
                    state.getDurationMs(), json.writeValueAsString(state), state.getId(), Instant.now());
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalStateException("Could not serialize plan execution history", error);
        }
    }

    private static boolean temporary(String planPath) {
        return planPath != null && (planPath.contains("/tmp/") || planPath.endsWith("-tmp-plan.yaml"));
    }

    @Transactional(readOnly = true)
    public List<PlanExecutionHistoryDto> list(String projectId) {
        return repository.findByProjectIdOrderByStartedAtDesc(projectId).stream().map(this::toDto).toList();
    }

    private PlanExecutionHistoryDto toDto(PlanExecutionHistoryEntity entity) {
        PlanExecutionHistoryDto dto = new PlanExecutionHistoryDto();
        dto.setId(entity.getId());
        dto.setProjectId(entity.getProjectId());
        dto.setPlanPath(entity.getPlanPath());
        dto.setPlanName(entity.getPlanName());
        dto.setStatus(entity.getStatus());
        dto.setStartedAt(entity.getStartedAt());
        dto.setFinishedAt(entity.getFinishedAt());
        dto.setDurationMs(entity.getDurationMs());
        dto.setState(entity.getState());
        return dto;
    }

    private static String project(String planPath) {
        int slash = planPath == null ? -1 : planPath.indexOf('/');
        return slash > 0 ? planPath.substring(0, slash) : "";
    }

    private static Instant instant(String value, Instant fallback) {
        if (value == null || value.isBlank()) return fallback;
        try { return Instant.parse(value); }
        catch (RuntimeException error) { return fallback; }
    }
}
