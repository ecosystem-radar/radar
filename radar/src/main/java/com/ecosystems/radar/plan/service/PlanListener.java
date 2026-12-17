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

package com.ecosystems.radar.plan.service;

import com.ecosystems.radar.plan.model.Plan;
import com.ecosystems.radar.plan.model.PlanItem;
import com.ecosystems.radar.plan.model.PlanItemExecutionResult;

/** Optional progress callback while a feature plan runs. */
public interface PlanListener {
    default void planStarted(Plan plan) {
    }

    default void featureStarted(int index, PlanItem item) {
    }

    default void featureFinished(int index, PlanItemExecutionResult result) {
    }
}
