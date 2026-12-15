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

package com.ecosystems.orchestrator.runners.service;

import com.ecosystems.orchestrator.config.OrchestratorProperties;
import com.ecosystems.orchestrator.runners.model.Runner;
import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.model.RunnerHealth;
import com.ecosystems.orchestrator.runners.model.RunnerRegistrationRequest;
import com.ecosystems.orchestrator.runners.repository.RunnerRepository;
import com.ecosystems.orchestrator.runners.runner.http.service.HttpRunnerService;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Keeps registered runners and routes commands/health checks to them. */
@Service
@RequiredArgsConstructor
public class RunnersRegistry {

    private final RunnerRepository repository;
    private final HttpRunnerService httpRunnerService;
    private final OrchestratorProperties properties;

    @PostConstruct
    void registerDefaultRunner() {
        register(new RunnerRegistrationRequest(
                properties.getRunnerId(),
                properties.getRunnerUrl(),
                properties.getRunnerType(),
                List.of("docker"),
                "Local Docker Compose runner"));
    }

    public Runner register(RunnerRegistrationRequest request) {
        return repository.save(httpRunnerService.create(request));
    }

    public List<Runner> runners() {
        return repository.findAll();
    }

    public Runner findFor(String ecosystem) {
        return repository.findAll().stream()
                .filter(runner -> !"DOWN".equals(runner.getStatus()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no runner available for " + ecosystem));
    }

    public RunnerCommandResult execute(RunnerCommand command) {
        Runner runner = findFor(command.getEcosystemId());
        synchronized (runner) {
            return runner.getDefinition().getRunnerService().execute(runner, command);
        }
    }

    public RunnerHealth health(String name) {
        Runner runner = find(name);
        synchronized (runner) {
            return runner.getDefinition().getRunnerService().health(runner);
        }
    }

    public Runner poll(String name) {
        Runner runner = find(name);
        synchronized (runner) {
            RunnerHealth health = runner.getDefinition().getRunnerService().health(runner);
            runner.setStatus(health.getStatus());
            runner.setLastSeenAt(Instant.now());
            return repository.save(runner);
        }
    }

    public Runner heartbeat(String name, RunnerHealth health) {
        Runner runner = find(name);
        synchronized (runner) {
            runner.setStatus(health.getStatus());
            runner.setLastSeenAt(Instant.now());
            return repository.save(runner);
        }
    }

    private Runner find(String name) {
        return repository.findByName(name)
                .orElseThrow(() -> new IllegalArgumentException("runner not found: " + name));
    }
}
