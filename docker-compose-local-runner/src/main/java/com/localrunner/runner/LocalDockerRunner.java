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

package com.localrunner.runner;

import com.ecosystems.orchestrator.runners.model.Runner;
import com.ecosystems.orchestrator.runners.model.RunnerDefinition;
import java.time.Instant;

/** Metadata model for the local Docker Compose runner. Execution lives in its definition. */
public class LocalDockerRunner implements Runner {

    public static final String ID = "local-docker";
    public static final String TYPE = "local-docker";

    private final String endpoint;
    private final RunnerDefinition definition;
    private final Instant registeredAt = Instant.now();
    private String status = "UP";
    private Instant lastSeenAt = Instant.now();

    public LocalDockerRunner(String endpoint, RunnerDefinition definition) {
        this.endpoint = endpoint;
        this.definition = definition;
    }

    @Override
    public String getName() {
        return ID;
    }

    @Override
    public String getEndpoint() {
        return endpoint;
    }

    @Override
    public RunnerDefinition getDefinition() {
        return definition;
    }

    @Override
    public String getStatus() {
        return status;
    }

    @Override
    public void setStatus(String status) {
        this.status = status;
    }

    @Override
    public Instant getRegisteredAt() {
        return registeredAt;
    }

    @Override
    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    @Override
    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
