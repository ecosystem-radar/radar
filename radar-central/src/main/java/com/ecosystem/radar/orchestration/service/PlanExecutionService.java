/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.orchestration.service;

import com.ecosystem.radar.orchestration.model.PlanRunState;
import com.ecosystem.radar.orchestration.runner.RunnerClient;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import com.ecosystem.radar.tests.plan.history.service.PlanExecutionHistoryService;
import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import com.ecosystems.radar.feature.model.TestStatus;
import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.model.PlanExecutionResult;
import com.ecosystems.radar.plan.model.PlanItem;
import com.ecosystems.radar.plan.model.PlanItemExecutionResult;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/** Internal single-thread execution queue; persistence is the only run state. */
@Service
@RequiredArgsConstructor
public class PlanExecutionService {

    private final PlanExecutionHistoryService history;
    private final RunnerClient runners;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public void submit(UUID historyId, Plan plan, String branchId) {
        executor.submit(() -> execute(historyId, plan, branchId));
    }

    public void submitStop(UUID historyId) {
        executor.submit(() -> history.finishStopped(historyId));
    }

    private void execute(UUID historyId, Plan plan, String branchId) {
        PlanRunState state = history.markRunning(historyId);
        if (state == null) {
            history.finishStopped(historyId);
            return;
        }
        boolean anyFailed = false;
        try {
            for (int index = 0; index < plan.getFeatures().size(); index++) {
                if (history.isStopping(historyId)) {
                    finishState(historyId, state, "STOPPED");
                    return;
                }
                PlanItem item = plan.getFeatures().get(index);
                state.setCurrentFeatureIndex(index);
                state.setCurrentFeatureId(item.getFeatureId());
                state.setCurrentEcosystemId(item.getEcosystemId());
                if (index < state.getFeatureStatuses().size()) {
                    state.getFeatureStatuses().get(index).setStatus("RUNNING");
                }
                history.saveProgress(historyId, state);

                long itemStart = System.nanoTime();
                String groundId = null;
                FeatureExecutionResult featureResult = null;
                String status;
                String error = null;
                try {
                    groundId = runners.startGround(plan.getProjectId(), branchId,
                            ecosystemName(item.getEcosystemId()));
                    state.setCurrentGroundId(groundId);
                    history.saveProgress(historyId, state);
                    if (history.isStopping(historyId)) {
                        status = "STOPPED";
                    } else {
                        featureResult = runners.runFeature(groundId, plan.getProjectId(), branchId,
                                item.getFeatureId());
                        status = featureResult.getStatus();
                        if (!TestStatus.PASSED.equals(status)) anyFailed = true;
                    }
                } catch (RuntimeException failure) {
                    status = TestStatus.FAILED;
                    error = failure.getMessage();
                    anyFailed = true;
                } finally {
                    if (groundId != null) {
                        runners.stopGround(groundId);
                        state.setCurrentGroundId(null);
                        history.saveProgress(historyId, state);
                    }
                }
                if (history.isStopping(historyId)) {
                    status = "STOPPED";
                }
                PlanItemExecutionResult itemResult = new PlanItemExecutionResult(
                        item.getFeatureId(), item.getEcosystemId(), status,
                        (System.nanoTime() - itemStart) / 1_000_000L, featureResult, error);
                if (index < state.getFeatureStatuses().size()) {
                    state.getFeatureStatuses().set(index, itemResult);
                }
                state.getFeatures().add(itemResult);
                state.setCompletedFeatures(index + 1);
                state.setCurrentFeatureIndex(-1);
                state.setCurrentFeatureId(null);
                state.setCurrentEcosystemId(null);
                history.saveProgress(historyId, state);
                if ("STOPPED".equals(status)) {
                    finishState(historyId, state, "STOPPED");
                    return;
                }
            }
            finishState(historyId, state, anyFailed ? TestStatus.FAILED : TestStatus.PASSED);
        } catch (RuntimeException failure) {
            state.setError(failure.getMessage());
            stopCurrentGround(state);
            finishState(historyId, state, TestStatus.FAILED);
        }
    }

    private void finishState(UUID historyId, PlanRunState state, String status) {
        state.setStatus(status);
        state.setFinishedAt(Instant.now().toString());
        state.setDurationMs(elapsed(state));
        state.setCurrentFeatureIndex(-1);
        state.setCurrentFeatureId(null);
        state.setCurrentEcosystemId(null);
        PlanExecutionResult result = new PlanExecutionResult(state.getName(), status, state.getDurationMs(),
                List.copyOf(state.getFeatures()));
        state.setResult(result);
        history.finish(historyId, state, status);
    }

    private void stopCurrentGround(PlanRunState state) {
        if (state.getCurrentGroundId() != null) {
            runners.stopGround(state.getCurrentGroundId());
            state.setCurrentGroundId(null);
        }
    }

    private static long elapsed(PlanRunState state) {
        try {
            return Duration.between(Instant.parse(state.getStartedAt()), Instant.now()).toMillis();
        } catch (RuntimeException ignored) {
            return state.getDurationMs();
        }
    }

    private static String ecosystemName(String ecosystemId) {
        String withoutExtension = ecosystemId.endsWith(".json")
                ? ecosystemId.substring(0, ecosystemId.length() - 5) : ecosystemId;
        int slash = withoutExtension.lastIndexOf('/');
        return slash >= 0 ? withoutExtension.substring(slash + 1) : withoutExtension;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterrupted() {
        List<PlanExecutionHistoryDto> active = new ArrayList<>(history.active());
        for (PlanExecutionHistoryDto run : active) {
            JsonNode state = run.getState();
            if (state != null && state.hasNonNull("currentGroundId")) {
                runners.stopGround(state.get("currentGroundId").asText());
            }
            history.failInterrupted(run.getId());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
