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

package com.ecosystems.radar.featureplan.service;

import com.ecosystems.radar.feature.model.TestStatus;
import com.ecosystems.radar.featureplan.model.FeaturePlan;
import com.ecosystems.radar.featureplan.model.FeaturePlanItem;
import com.ecosystems.radar.featureplan.model.FeaturePlanItemExecutionResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanExecutionResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanRunState;
import com.ecosystems.radar.featureplan.repository.FeaturePlanRepository;
import com.ecosystems.radar.project.ProjectBranchContext;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FeaturePlanExecutionService {

    private final FeaturePlanRepository repository;
    private final FeaturePlanService planService;
    private static final Logger log = LoggerFactory.getLogger(FeaturePlanExecutionService.class);
    private final Map<String, FeaturePlanRunState> runs = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Autowired(required = false)
    private List<PlanExecutionListener> listeners = List.of();

    public FeaturePlanRunState start(String planPath, String branchId) {
        String previous = ProjectBranchContext.get();
        ProjectBranchContext.set(branchId);
        FeaturePlan plan;
        try {
            plan = repository.load(planPath);
        } finally {
            if (previous == null || previous.isBlank()) ProjectBranchContext.clear();
            else ProjectBranchContext.set(previous);
        }
        return start(plan, planPath, branchId);
    }

    public FeaturePlanRunState start(FeaturePlan plan, String planId, String branchId) {
        FeaturePlanRunState state = new FeaturePlanRunState();
        state.setId(UUID.randomUUID().toString());
        state.setPlanId(planId);
        state.setBranchId(branchId);
        state.setName(plan.getName());
        state.setStatus("RUNNING");
        state.setStartedAt(Instant.now().toString());
        state.setTotalFeatures(plan.getFeatures().size());
        state.setFeatureStatuses(new java.util.ArrayList<>(plan.getFeatures().stream()
                .map(item -> new com.ecosystems.radar.featureplan.model.FeaturePlanItemExecutionResult(
                        item.getFeatureId(), item.getEcosystemId(), "NOT_RUN", 0, null, null))
                .toList()));
        runs.put(state.getId(), state);
        notifyStarted(state);
        executor.submit(() -> execute(state, plan, branchId));
        return state;
    }

    public Optional<FeaturePlanRunState> get(String id) {
        return Optional.ofNullable(runs.get(id));
    }

    public List<FeaturePlanRunState> running() {
        return runs.values().stream()
                .filter(state -> "RUNNING".equals(state.getStatus()))
                .sorted(java.util.Comparator.comparing(FeaturePlanRunState::getStartedAt))
                .toList();
    }

    private void execute(FeaturePlanRunState state, FeaturePlan plan, String branchId) {
        String previous = ProjectBranchContext.get();
        ProjectBranchContext.set(branchId);
        try {
            FeaturePlanExecutionResult result = planService.run(plan, branchId, new FeaturePlanListener() {
                @Override
                public void planStarted(FeaturePlan plan) {
                    state.setName(plan.getName());
                    state.setTotalFeatures(plan.getFeatures().size());
                }

                @Override
                public void featureStarted(int index, FeaturePlanItem item) {
                    state.setCurrentFeatureIndex(index);
                    state.setCurrentFeatureId(item.getFeatureId());
                    state.setCurrentEcosystemId(item.getEcosystemId());
                    if (index >= 0 && index < state.getFeatureStatuses().size()) {
                        state.getFeatureStatuses().get(index).setStatus("RUNNING");
                    }
                    notifyUpdated(state);
                }

                @Override
                public void featureFinished(int index, FeaturePlanItemExecutionResult item) {
                    state.getFeatures().add(item);
                    if (index >= 0 && index < state.getFeatureStatuses().size()) {
                        state.getFeatureStatuses().set(index, item);
                    }
                    state.setCompletedFeatures(index + 1);
                    state.setCurrentFeatureIndex(-1);
                    state.setCurrentFeatureId(null);
                    state.setCurrentEcosystemId(null);
                    notifyUpdated(state);
                }
            });
            state.setResult(result);
            state.setStatus(result.getStatus());
            state.setDurationMs(result.getDurationMs());
            state.setFinishedAt(Instant.now().toString());
            state.setCompletedFeatures(state.getTotalFeatures());
            state.setCurrentFeatureIndex(-1);
            state.setCurrentFeatureId(null);
            state.setCurrentEcosystemId(null);
            notifyUpdated(state);
        } catch (RuntimeException e) {
            state.setStatus(TestStatus.FAILED);
            state.setError(e.getMessage());
            state.setDurationMs(elapsed(state));
            state.setFinishedAt(Instant.now().toString());
            state.setCurrentFeatureIndex(-1);
            state.setCurrentFeatureId(null);
            state.setCurrentEcosystemId(null);
            notifyUpdated(state);
        } finally {
            if (previous == null || previous.isBlank()) ProjectBranchContext.clear();
            else ProjectBranchContext.set(previous);
        }
    }

    private static long elapsed(FeaturePlanRunState state) {
        try {
            return Duration.between(Instant.parse(state.getStartedAt()), Instant.now()).toMillis();
        } catch (RuntimeException ignored) {
            return state.getDurationMs();
        }
    }

    private void notifyStarted(FeaturePlanRunState state) {
        for (PlanExecutionListener listener : listeners) {
            try { listener.started(state); }
            catch (RuntimeException error) { log.warn("plan history start failed: {}", error.getMessage()); }
        }
    }

    private void notifyUpdated(FeaturePlanRunState state) {
        for (PlanExecutionListener listener : listeners) {
            try { listener.updated(state); }
            catch (RuntimeException error) { log.warn("plan history update failed: {}", error.getMessage()); }
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
