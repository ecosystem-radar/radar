/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.history.service;

import lombok.NonNull;
import com.ecosystem.radar.orchestration.model.PlanRunState;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.history.entity.PlanExecutionHistoryEntity;
import com.ecosystem.radar.tests.plan.history.repository.PlanExecutionHistoryRepository;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.model.PlanItemExecutionResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Plan execution history is the live run state. The history row id is the run id;
 * there is no in-memory run registry.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PlanExecutionHistoryService {

    private final PlanExecutionHistoryRepository repository;
    private final ObjectMapper json;

    public synchronized PlanRunState create(@NonNull Plan plan, @NonNull String branchId) {
        return create(plan, branchId, Map.of());
    }

    public synchronized PlanRunState create(@NonNull Plan plan, @NonNull String branchId,
                                             @NonNull Map<String, String> variables) {
        String branch = UUID.fromString(branchId).toString();
        if (!repository.findByPlanIdAndBranchIdAndStatusIn(plan.getPlanId(), branch,
                List.of("QUEUED", "RUNNING", "STOPPING")).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A plan is already queued or running for this plan and branch");
        }
        String id = UUID.randomUUID().toString();
        repository.deleteByPlanIdAndBranchId(plan.getPlanId(), branch);
        if (temporary(plan.getPlanId())) {
            repository.deleteTemporaryExcept(plan.getPlanId(), branch);
        }
        Instant now = Instant.now();
        PlanRunState state = new PlanRunState();
        state.setId(id.toString());
        state.setPlanId(plan.getPlanId());
        state.setBranchId(branchId);
        state.setName(plan.getName());
        state.setStatus("QUEUED");
        state.setStartedAt(now.toString());
        state.setTotalFeatures(plan.getFeatures().size());
        state.setFeatureStatuses(new ArrayList<>(plan.getFeatures().stream()
                .map(item -> new PlanItemExecutionResult(item.getFeatureId(), item.getEcosystemId(),
                        "NOT_RUN", 0, null, null))
                .toList()));
        state.setVariables(new LinkedHashMap<>(variables));

        PlanExecutionHistoryEntity entity = new PlanExecutionHistoryEntity();
        entity.setId(id);
        entity.setPlanId(plan.getPlanId());
        entity.setBranchId(branch);
        entity.setPlanName(plan.getName() == null ? plan.getPlanId() : plan.getName());
        entity.setStatus("QUEUED");
        entity.setStartedAt(now);
        entity.setState(write(state));
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        repository.save(entity);
        return state;
    }

    public synchronized PlanRunState markRunning(@NonNull String id) {
        PlanExecutionHistoryEntity entity = required(id);
        if (!"QUEUED".equals(entity.getStatus())) return null;
        PlanRunState state = read(entity);
        state.setStatus("RUNNING");
        entity.setStatus("RUNNING");
        entity.setState(write(state));
        entity.setUpdatedAt(Instant.now());
        repository.save(entity);
        return state;
    }

    public synchronized boolean isStopping(@NonNull String id) {
        return repository.findById(id).map(entity -> "STOPPING".equals(entity.getStatus())).orElse(false);
    }

    public synchronized void saveProgress(@NonNull String id, @NonNull PlanRunState state) {
        PlanExecutionHistoryEntity entity = required(id);
        if ("STOPPING".equals(entity.getStatus())) {
            state.setStatus("STOPPING");
        } else if ("RUNNING".equals(entity.getStatus())) {
            state.setStatus("RUNNING");
        }
        entity.setState(write(state));
        entity.setUpdatedAt(Instant.now());
        repository.save(entity);
    }

    public synchronized PlanExecutionHistoryDto finish(@NonNull String id, @NonNull PlanRunState state, @NonNull String status) {
        PlanExecutionHistoryEntity entity = required(id);
        if (terminal(entity.getStatus())) return dto(entity);
        String finalStatus = "STOPPING".equals(entity.getStatus()) ? "STOPPED" : status;
        state.setStatus(finalStatus);
        if (state.getResult() != null) {
            state.getResult().setStatus(finalStatus);
        }
        Instant now = Instant.now();
        state.setFinishedAt(now.toString());
        if (state.getDurationMs() == 0) state.setDurationMs(elapsed(state, now));
        entity.setStatus(finalStatus);
        entity.setFinishedAt(now);
        entity.setDurationMs(state.getDurationMs());
        entity.setState(write(state));
        entity.setUpdatedAt(now);
        repository.save(entity);
        return dto(entity);
    }

    public synchronized PlanExecutionHistoryDto requestStop(@NonNull String id) {
        PlanExecutionHistoryEntity entity = required(id);
        if (terminal(entity.getStatus())) return dto(entity);
        PlanRunState state = read(entity);
        state.setStatus("STOPPING");
        entity.setStatus("STOPPING");
        entity.setState(write(state));
        entity.setUpdatedAt(Instant.now());
        repository.save(entity);
        return dto(entity);
    }

    public synchronized void finishStopped(@NonNull String id) {
        PlanExecutionHistoryEntity entity = required(id);
        if (terminal(entity.getStatus())) return;
        PlanRunState state = read(entity);
        Instant now = Instant.now();
        state.setStatus("STOPPED");
        state.setFinishedAt(now.toString());
        state.setDurationMs(elapsed(state, now));
        if (state.getResult() != null) state.getResult().setStatus("STOPPED");
        entity.setStatus("STOPPED");
        entity.setFinishedAt(now);
        entity.setDurationMs(state.getDurationMs());
        entity.setState(write(state));
        entity.setUpdatedAt(now);
        repository.save(entity);
    }

    public synchronized void failInterrupted(@NonNull String id) {
        PlanExecutionHistoryEntity entity = required(id);
        if (terminal(entity.getStatus())) return;
        PlanRunState state = read(entity);
        Instant now = Instant.now();
        state.setStatus("FAILED");
        state.setError("plan execution interrupted by central restart");
        state.setFinishedAt(now.toString());
        state.setDurationMs(elapsed(state, now));
        if (state.getResult() != null) state.getResult().setStatus("FAILED");
        entity.setStatus("FAILED");
        entity.setFinishedAt(now);
        entity.setDurationMs(state.getDurationMs());
        entity.setState(write(state));
        entity.setUpdatedAt(now);
        repository.save(entity);
    }

    @Transactional(readOnly = true)
    public synchronized @Nullable PlanExecutionHistoryDto latestBranchRun(@NonNull String branchId) {
        return repository.findFirstByBranchIdOrderByStartedAtDesc(branchId)
                .map(this::dto)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public synchronized List<PlanExecutionHistoryDto> list(@NonNull String projectId, @NonNull String branchId) {
        return repository.findByPlanIdStartingWithAndBranchIdOrderByStartedAtDesc("/" + projectId + "/",
                branchId).stream().map(this::dto).toList();
    }

    public synchronized void deleteByBranchId(@NonNull String branchId) {
        repository.deleteByBranchId(branchId);
    }

    @Transactional(readOnly = true)
    public synchronized Optional<PlanExecutionHistoryDto> get(@NonNull String id) {
        return repository.findById(id).map(this::dto);
    }

    @Transactional(readOnly = true)
    public synchronized List<PlanExecutionHistoryDto> active() {
        return repository.findByStatusIn(List.of("QUEUED", "RUNNING", "STOPPING")).stream().map(this::dto).toList();
    }

    private PlanExecutionHistoryEntity required(String id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "plan execution not found: " + id));
    }

    private PlanRunState read(PlanExecutionHistoryEntity entity) {
        try {
            return json.treeToValue(entity.getState(), PlanRunState.class);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not read plan execution history " + entity.getId(), error);
        }
    }

    private JsonNode write(PlanRunState state) {
        return json.valueToTree(state);
    }

    private PlanExecutionHistoryDto dto(PlanExecutionHistoryEntity entity) {
        PlanExecutionHistoryDto dto = new PlanExecutionHistoryDto();
        dto.setId(entity.getId());
        dto.setPlanId(entity.getPlanId());
        dto.setBranchId(entity.getBranchId() == null ? null : entity.getBranchId().toString());
        dto.setPlanName(entity.getPlanName());
        dto.setStatus(entity.getStatus());
        dto.setStartedAt(entity.getStartedAt());
        dto.setFinishedAt(entity.getFinishedAt());
        dto.setDurationMs(entity.getDurationMs());
        dto.setState(entity.getState());
        return dto;
    }

    private static boolean terminal(String status) {
        return "PASSED".equals(status) || "FAILED".equals(status) || "STOPPED".equals(status);
    }

    private static boolean temporary(String planPath) {
        return planPath.contains("/tmp/") || planPath.endsWith("-tmp-plan.yaml");
    }

    private static long elapsed(PlanRunState state, Instant now) {
        try {
            return Duration.between(Instant.parse(state.getStartedAt()), now).toMillis();
        } catch (RuntimeException ignored) {
            return state.getDurationMs();
        }
    }
}
