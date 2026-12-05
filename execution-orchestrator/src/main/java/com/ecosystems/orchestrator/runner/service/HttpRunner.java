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

package com.ecosystems.orchestrator.runner.service;

import com.ecosystems.orchestrator.runner.Runner;
import com.ecosystems.orchestrator.runner.model.RunnerCommand;
import com.ecosystems.orchestrator.runner.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runner.model.RunnerHealth;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Client-side Runner proxy for one registered remote endpoint. */
public class HttpRunner implements Runner {

    private final String endpoint;
    private final RestClient client;

    public HttpRunner(String endpoint, RestClient client) {
        this.endpoint = endpoint;
        this.client = client;
    }

    @Override
    public RunnerCommandResult execute(RunnerCommand command) {
        try {
            RunnerCommandResult result = client.post()
                    .uri(endpoint() + "/internal/runner/commands")
                    .body(command)
                    .retrieve()
                    .body(RunnerCommandResult.class);
            return result == null ? RunnerCommandResult.failed("runner returned no result") : result;
        } catch (RestClientException error) {
            return RunnerCommandResult.failed("runner call failed: " + error.getMessage());
        }
    }

    @Override
    public RunnerHealth health() {
        try {
            RunnerHealth health = client.get()
                    .uri(endpoint() + "/internal/runner/health")
                    .retrieve()
                    .body(RunnerHealth.class);
            return health == null
                    ? new RunnerHealth(null, null, "DOWN", "runner returned no health")
                    : health;
        } catch (RestClientException error) {
            return new RunnerHealth(null, null, "DOWN", error.getMessage());
        }
    }

    private String endpoint() {
        return endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
    }
}
