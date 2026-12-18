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

package com.ecosystems.radar.plan.model;

import lombok.NoArgsConstructor;
import org.springframework.lang.Nullable;
import lombok.NonNull;
import com.ecosystems.radar.feature.model.FeatureExecutionResult;
import lombok.AllArgsConstructor;
import lombok.Data;

/** Result of one feature/ecosystem item in a plan. */
@NoArgsConstructor
@Data
@AllArgsConstructor
public class PlanItemExecutionResult {
    @NonNull
    private String featureId;
    @NonNull
    private String ecosystemId;
    @NonNull
    private String status;
    private long durationMs;
    @Nullable
    private FeatureExecutionResult featureResult;
    @Nullable
    private String error;
}
