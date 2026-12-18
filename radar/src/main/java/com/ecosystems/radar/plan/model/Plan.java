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
import lombok.NonNull;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

/** Parsed feature plan YAML. */
@NoArgsConstructor
@Data
@AllArgsConstructor
public class Plan {
    @NonNull
    private String planId;
    @NonNull
    private String projectId;
    @NonNull
    private String name;
    @NonNull
    private String displayName;
    @NonNull
    private String description;
    @NonNull
    private List<PlanItem> features;
}
