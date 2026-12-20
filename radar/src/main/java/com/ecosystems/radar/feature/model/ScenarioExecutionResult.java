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

package com.ecosystems.radar.feature.model;

import lombok.NoArgsConstructor;
import lombok.NonNull;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.lang.Nullable;

/** Result of executing one scenario. */
@NoArgsConstructor
@Data
@AllArgsConstructor
public class ScenarioExecutionResult {
    @NonNull
    private String name;
    @NonNull
    private String status;
    private long durationMs;
    @NonNull
    private List<StepExecutionResult> steps;

    /**
     * Diagnostic Verify results from the optional On fail block, or null for
     * results stored by radar versions that predate the block.
     */
    @Nullable
    private List<StepExecutionResult> onFailSteps;
}
