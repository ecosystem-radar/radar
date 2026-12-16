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

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.FeatureResult;
import com.ecosystems.radar.feature.model.TestStatus;
import com.ecosystems.radar.feature.service.TestFeatureService;
import com.ecosystems.radar.featureplan.model.FeaturePlan;
import com.ecosystems.radar.featureplan.model.FeaturePlanItem;
import com.ecosystems.radar.featureplan.model.FeaturePlanItemResult;
import com.ecosystems.radar.featureplan.model.FeaturePlanResult;
import com.ecosystems.radar.featureplan.repository.FeaturePlanRepository;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FeaturePlanService {

    private final FeaturePlanRepository repository;
    private final TestFeatureService features;
    private final GroundLifecycleClient grounds;

    @Autowired(required = false)
    private PlanFeatureExecutor remoteExecutor;

    public FeaturePlanResult run(String planPath, String branchId) {
        return run(planPath, branchId, new FeaturePlanListener() {
        });
    }

    public FeaturePlanResult run(String planPath, String branchId, FeaturePlanListener listener) {
        String previous = com.ecosystems.radar.project.ProjectBranchContext.get();
        com.ecosystems.radar.project.ProjectBranchContext.set(branchId);
        try {
            return run(repository.load(planPath), branchId, listener);
        } finally {
            restore(previous);
        }
    }

    public FeaturePlanResult run(FeaturePlan plan, String branchId, FeaturePlanListener listener) {
        String previous = com.ecosystems.radar.project.ProjectBranchContext.get();
        com.ecosystems.radar.project.ProjectBranchContext.set(branchId);
        try {
            return execute(plan, branchId, listener);
        } finally {
            restore(previous);
        }
    }

    private FeaturePlanResult execute(FeaturePlan plan, String branchId, FeaturePlanListener listener) {
        listener.planStarted(plan);
        long planStart = System.nanoTime();
        List<FeaturePlanItemResult> results = new ArrayList<>();
        boolean anyFailed = false;

        int index = 0;
        try {
            for (FeaturePlanItem item : plan.getFeatures()) {
                String fullFeaturePath = item.getFeatureId();
                listener.featureStarted(index, item);
                long itemStart = System.nanoTime();
                String status;
                String error = null;
                FeatureResult featureResult = null;
                try {
                    if (remoteExecutor != null) {
                        featureResult = remoteExecutor.run(plan.getProjectId(), branchId,
                                ecosystemName(item.getEcosystemId()), fullFeaturePath);
                    } else {
                        grounds.prepare(ecosystemName(item.getEcosystemId()));
                        featureResult = features.run(fullFeaturePath);
                    }
                    status = featureResult.getStatus();
                    if (!TestStatus.PASSED.equals(status)) {
                        anyFailed = true;
                    }
                } catch (RuntimeException e) {
                    status = TestStatus.FAILED;
                    error = e.getMessage();
                    anyFailed = true;
                    if (remoteExecutor != null) remoteExecutor.reset(); else grounds.reset();
                }
                FeaturePlanItemResult itemResult = new FeaturePlanItemResult(
                        item.getFeatureId(),
                        item.getEcosystemId(),
                        status,
                        elapsedMillis(itemStart),
                        featureResult,
                        error);
                listener.featureFinished(index, itemResult);
                results.add(itemResult);
                index++;
            }

            return new FeaturePlanResult(
                    plan.getName(),
                    anyFailed ? TestStatus.FAILED : TestStatus.PASSED,
                    elapsedMillis(planStart),
                    List.copyOf(results));
        } finally {
            if (remoteExecutor != null) remoteExecutor.reset(); else grounds.stopCurrent();
        }
    }

    private static void restore(String previous) {
        if (previous == null || previous.isBlank()) com.ecosystems.radar.project.ProjectBranchContext.clear();
        else com.ecosystems.radar.project.ProjectBranchContext.set(previous);
    }

    private static String ecosystemName(String ecosystemId) {
        String withoutExtension = ecosystemId.endsWith(".json")
                ? ecosystemId.substring(0, ecosystemId.length() - 5) : ecosystemId;
        int slash = withoutExtension.lastIndexOf('/');
        return slash >= 0 ? withoutExtension.substring(slash + 1) : withoutExtension;
    }

    private static long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }
}
