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
import com.ecosystems.radar.featureplan.model.FeaturePlanItemResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanRunState;
import com.ecosystems.radar.featureplan.repository.FeaturePlanRepository;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FeaturePlanExecutionService {

    private final FeaturePlanRepository repository;
    private final FeaturePlanService planService;
    private final Map<String, FeaturePlanRunState> runs = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public FeaturePlanRunState start(String planPath) {
        FeaturePlan plan = repository.load(planPath);
        FeaturePlanRunState state = new FeaturePlanRunState();
        state.setId(UUID.randomUUID().toString());
        state.setPlanPath(planPath);
        state.setName(plan.getName());
        state.setStatus("RUNNING");
        state.setStartedAt(Instant.now().toString());
        state.setTotalFeatures(plan.getFeatures().size());
        state.setFeatureStatuses(new java.util.ArrayList<>(plan.getFeatures().stream()
                .map(item -> new com.ecosystems.radar.featureplan.model.FeaturePlanItemResult(
                        item.getFeature(), item.getEcosystem(), "NOT_RUN", 0, null, null))
                .toList()));
        runs.put(state.getId(), state);
        executor.submit(() -> execute(state, planPath));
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

    private void execute(FeaturePlanRunState state, String planPath) {
        try {
            FeaturePlanResult result = planService.run(planPath, new FeaturePlanListener() {
                @Override
                public void planStarted(FeaturePlan plan) {
                    state.setName(plan.getName());
                    state.setTotalFeatures(plan.getFeatures().size());
                }

                @Override
                public void featureStarted(int index, FeaturePlanItem item) {
                    state.setCurrentFeatureIndex(index);
                    state.setCurrentFeature(item.getFeature());
                    state.setCurrentEcosystem(item.getEcosystem());
                    if (index >= 0 && index < state.getFeatureStatuses().size()) {
                        state.getFeatureStatuses().get(index).setStatus("RUNNING");
                    }
                }

                @Override
                public void featureFinished(int index, FeaturePlanItemResult item) {
                    state.getFeatures().add(item);
                    if (index >= 0 && index < state.getFeatureStatuses().size()) {
                        state.getFeatureStatuses().set(index, item);
                    }
                    state.setCompletedFeatures(index + 1);
                    state.setCurrentFeatureIndex(-1);
                    state.setCurrentFeature(null);
                    state.setCurrentEcosystem(null);
                }
            });
            state.setResult(result);
            state.setStatus(result.getStatus());
            state.setCompletedFeatures(state.getTotalFeatures());
            state.setCurrentFeatureIndex(-1);
            state.setCurrentFeature(null);
            state.setCurrentEcosystem(null);
        } catch (RuntimeException e) {
            state.setStatus(TestStatus.FAILED);
            state.setError(e.getMessage());
            state.setCurrentFeatureIndex(-1);
            state.setCurrentFeature(null);
            state.setCurrentEcosystem(null);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
