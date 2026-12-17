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

package com.ecosystems.radar.featureplan.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/** Mutable progress state for one asynchronous plan run. */
@Data
public class FeaturePlanRunState {
    private String id;
    private String planId;
    private String branchId;
    private String name;
    private String status;
    private String startedAt;
    private int totalFeatures;
    private int completedFeatures;
    private int currentFeatureIndex = -1;
    private String currentFeatureId;
    private String currentEcosystemId;
    private List<FeaturePlanItemExecutionResult> features = new ArrayList<>();
    private List<FeaturePlanItemExecutionResult> featureStatuses = new ArrayList<>();
    private FeaturePlanExecutionResult result;
    private String error;
    private String finishedAt;
    private long durationMs;
}
