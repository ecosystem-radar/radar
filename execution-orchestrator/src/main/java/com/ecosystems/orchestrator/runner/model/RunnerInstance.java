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

package com.ecosystems.orchestrator.runner.model;

import com.ecosystems.orchestrator.runner.Runner;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A concrete registered runner: its own name and endpoint plus a shared definition. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RunnerInstance {
    private String name;
    private String endpoint;
    private RunnerDefinition definition;
    private String status;
    private Instant registeredAt;
    private Instant lastSeenAt;

    @JsonIgnore
    private Runner runner;

    public RunnerInstance(String name, String endpoint, RunnerDefinition definition,
                          String status, Instant registeredAt, Instant lastSeenAt) {
        this(name, endpoint, definition, status, registeredAt, lastSeenAt, null);
    }
}
