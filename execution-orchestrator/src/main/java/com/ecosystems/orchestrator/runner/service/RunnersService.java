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

import com.ecosystems.orchestrator.config.OrchestratorProperties;
import com.ecosystems.orchestrator.runner.model.RunnerCommand;
import com.ecosystems.orchestrator.runner.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runner.model.RunnerDefinition;
import com.ecosystems.orchestrator.runner.model.RunnerHealth;
import com.ecosystems.orchestrator.runner.model.RunnerInstance;
import com.ecosystems.orchestrator.runner.model.RunnerRegistrationRequest;
import com.ecosystems.orchestrator.runner.repository.RunnerRepository;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@RequiredArgsConstructor
public class RunnersService {

    private final RunnerRepository repository;
    private final OrchestratorProperties properties;

    @PostConstruct
    void registerDefaultRunner() {
        register(new RunnerRegistrationRequest(
                properties.getRunnerId(),
                properties.getRunnerUrl(),
                new RunnerDefinition(properties.getRunnerType(), List.of("docker"),
                        "Local Docker Compose runner")));
    }

    public List<RunnerInstance> runners() {
        return repository.findAll();
    }

    public RunnerInstance register(RunnerRegistrationRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("runner name is required");
        }
        if (request.getEndpoint() == null || request.getEndpoint().isBlank()) {
            throw new IllegalArgumentException("runner endpoint is required");
        }
        RunnerDefinition definition = request.getDefinition() == null
                ? new RunnerDefinition("unknown", List.of(), "")
                : request.getDefinition();
        RunnerInstance runner = new RunnerInstance(
                request.getName(),
                request.getEndpoint(),
                definition,
                "UNKNOWN",
                Instant.now(),
                null,
                new HttpRunner(request.getEndpoint(), RestClient.create()));
        return repository.save(runner);
    }

    public RunnerInstance findFor(String ecosystem) {
        return repository.findAll().stream()
                .filter(runner -> !"DOWN".equals(runner.getStatus()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no runner available for " + ecosystem));
    }

    public RunnerCommandResult execute(RunnerCommand command) {
        RunnerInstance runner = findFor(command.getEcosystem());
        synchronized (runner) {
            return runner.getRunner().execute(command);
        }
    }

    public RunnerHealth health(String name) {
        RunnerInstance runner = find(name);
        synchronized (runner) {
            return runner.getRunner().health();
        }
    }

    public RunnerInstance poll(String name) {
        RunnerInstance runner = find(name);
        synchronized (runner) {
            RunnerHealth health = runner.getRunner().health();
            runner.setStatus(health.getStatus());
            runner.setLastSeenAt(Instant.now());
            return repository.save(runner);
        }
    }

    public RunnerInstance heartbeat(String name, RunnerHealth health) {
        RunnerInstance runner = find(name);
        synchronized (runner) {
            runner.setStatus(health.getStatus());
            runner.setLastSeenAt(Instant.now());
            return repository.save(runner);
        }
    }

    private RunnerInstance find(String name) {
        return repository.findByName(name)
                .orElseThrow(() -> new IllegalArgumentException("runner not found: " + name));
    }
}
