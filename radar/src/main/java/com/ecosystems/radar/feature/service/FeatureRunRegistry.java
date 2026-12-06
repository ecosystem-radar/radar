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

package com.ecosystems.radar.feature.service;

import com.ecosystems.radar.feature.model.FeatureResult;
import com.ecosystems.radar.feature.model.FeatureRunState;
import com.ecosystems.radar.feature.model.FeatureStepState;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Service;

/** In-memory registry of active and recently finished feature runs. */
@Service
public class FeatureRunRegistry {

    private final ConcurrentMap<String, FeatureRunState> runs = new ConcurrentHashMap<>();

    public FeatureRunState start(String featurePath) {
        FeatureRunState state = new FeatureRunState();
        state.setId(UUID.randomUUID().toString());
        state.setFeaturePath(featurePath);
        state.setStatus("RUNNING");
        state.setStartedAt(Instant.now().toString());
        runs.put(state.getId(), state);
        return state;
    }

    public Optional<FeatureRunState> get(String id) {
        return Optional.ofNullable(runs.get(id));
    }

    public List<FeatureRunState> running() {
        return runs.values().stream()
                .filter(state -> "RUNNING".equals(state.getStatus()))
                .sorted(Comparator.comparing(FeatureRunState::getStartedAt))
                .toList();
    }

    public void prepare(String id, int totalScenarios) {
        update(id, state -> state.setTotalScenarios(totalScenarios));
    }

    public void scenarioStarted(String id, String scenario) {
        update(id, state -> state.setCurrentScenario(scenario));
    }

    public void stepStarted(String id, String keyword, String text) {
        update(id, state -> {
            state.setCurrentStep((keyword + ' ' + text).trim());
            state.getSteps().add(new FeatureStepState(state.getCurrentScenario(), keyword, text, "RUNNING", null));
        });
    }

    public void stepFinished(String id, String keyword, String text, String status, String error) {
        update(id, state -> {
            for (int index = state.getSteps().size() - 1; index >= 0; index--) {
                FeatureStepState step = state.getSteps().get(index);
                if ("RUNNING".equals(step.getStatus())
                        && keyword.equals(step.getKeyword())
                        && text.equals(step.getText())) {
                    step.setStatus(status);
                    step.setError(error);
                    return;
                }
            }
            state.getSteps().add(new FeatureStepState(state.getCurrentScenario(), keyword, text, status, error));
        });
    }

    public void scenarioFinished(String id) {
        update(id, state -> {
            state.setCompletedScenarios(state.getCompletedScenarios() + 1);
            state.setCurrentScenario(null);
            state.setCurrentStep(null);
        });
    }

    public void finish(String id, FeatureResult result) {
        update(id, state -> {
            state.setStatus(result.getStatus());
            state.setCompletedScenarios(state.getTotalScenarios());
            state.setCurrentScenario(null);
            state.setCurrentStep(null);
        });
    }

    public void fail(String id, RuntimeException error) {
        update(id, state -> {
            state.setStatus("FAILED");
            state.setError(error.getMessage());
            state.setCurrentScenario(null);
            state.setCurrentStep(null);
        });
    }

    private void update(String id, java.util.function.Consumer<FeatureRunState> action) {
        FeatureRunState state = runs.get(id);
        if (state == null) return;
        synchronized (state) {
            action.accept(state);
        }
    }
}
