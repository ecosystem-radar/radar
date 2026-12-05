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

package com.ecosystems.orchestrator.runners.runner.http.service;

import com.ecosystems.orchestrator.runners.model.RunnerDefinition;
import com.ecosystems.orchestrator.runners.service.RunnerService;
import com.ecosystems.orchestrator.runners.model.Runner;
import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.model.RunnerHealth;
import com.ecosystems.orchestrator.runners.model.RunnerRegistrationRequest;
import com.ecosystems.orchestrator.runners.runner.http.model.HttpRunner;
import com.ecosystems.orchestrator.runners.runner.http.model.HttpRunnerDefinition;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Creates HTTP runners and implements their execution protocol. */
@Service
@RequiredArgsConstructor
public class HttpRunnerService implements RunnerService {

    private final RestClient client = RestClient.create();

    public Runner create(RunnerRegistrationRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("runner name is required");
        }
        if (request.getEndpoint() == null || request.getEndpoint().isBlank()) {
            throw new IllegalArgumentException("runner endpoint is required");
        }
        RunnerDefinition definition = new HttpRunnerDefinition(
                request.getType() == null || request.getType().isBlank() ? "http" : request.getType(),
                request.getCapabilities() == null ? List.of() : request.getCapabilities(),
                request.getDescription() == null ? "" : request.getDescription(),
                this);
        return new HttpRunner(request.getName(), request.getEndpoint(), definition);
    }

    @Override
    public RunnerCommandResult execute(Runner runner, RunnerCommand command) {
        try {
            RunnerCommandResult result = client.post()
                    .uri(endpoint(runner) + "/internal/runner/commands")
                    .body(command)
                    .retrieve()
                    .body(RunnerCommandResult.class);
            return result == null ? RunnerCommandResult.failed("runner returned no result") : result;
        } catch (RestClientException error) {
            return RunnerCommandResult.failed("runner call failed: " + error.getMessage());
        }
    }

    @Override
    public RunnerHealth health(Runner runner) {
        try {
            RunnerHealth health = client.get()
                    .uri(endpoint(runner) + "/internal/runner/health")
                    .retrieve()
                    .body(RunnerHealth.class);
            return health == null
                    ? new RunnerHealth(runner.getName(), runner.getDefinition().getType(),
                            "DOWN", "runner returned no health")
                    : health;
        } catch (RestClientException error) {
            return new RunnerHealth(runner.getName(), runner.getDefinition().getType(),
                    "DOWN", error.getMessage());
        }
    }

    private String endpoint(Runner runner) {
        String endpoint = runner.getEndpoint();
        return endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
    }
}
