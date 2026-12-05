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

package com.ecosystems.orchestrator.runners.runner.http.model;

import com.ecosystems.orchestrator.runners.model.RunnerDefinition;
import com.ecosystems.orchestrator.runners.model.Runner;
import java.time.Instant;
import lombok.Getter;

/** Concrete HTTP runner; execution is delegated to its definition's RunnerService. */
public class HttpRunner implements Runner {

    @Getter
    private final String name;
    @Getter
    private final String endpoint;
    @Getter
    private final RunnerDefinition definition;
    @Getter
    private final Instant registeredAt = Instant.now();
    @Getter
    private String status = "UNKNOWN";
    @Getter
    private Instant lastSeenAt;

    public HttpRunner(String name, String endpoint, RunnerDefinition definition) {
        this.name = name;
        this.endpoint = endpoint;
        this.definition = definition;
    }

    @Override
    public void setStatus(String status) {
        this.status = status;
    }

    @Override
    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
