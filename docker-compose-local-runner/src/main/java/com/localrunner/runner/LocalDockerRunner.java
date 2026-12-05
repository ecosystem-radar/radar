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
import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.model.RunnerDefinition;
import com.ecosystems.orchestrator.runners.service.RunnerService;
import com.ecosystems.orchestrator.runners.model.RunnerHealth;
import com.localrunner.containerlogs.service.RunnerUnitLogsService;
import com.localrunner.dockercompose.model.ComposeResult;
import com.localrunner.dockercompose.service.DockerComposeService;
import com.localrunner.dockercompose.service.TestRunnerContainerNetworkLinker;
import com.localrunner.groundstatus.service.RunnerStatusService;
import com.localrunner.runner.model.LocalDockerRunnerDefinition;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class LocalDockerRunner implements Runner {

    public static final String ID = "local-docker";
    public static final String TYPE = "local-docker";

    private final DockerComposeService compose;
    private final TestRunnerContainerNetworkLinker linker;
    private final RunnerStatusService statuses;
    private final RunnerUnitLogsService logsService;
    private final RunnerDefinition definition;
    private final Instant registeredAt = Instant.now();
    private String status = "UP";
    private Instant lastSeenAt = Instant.now();

    public LocalDockerRunner(DockerComposeService compose,
                             TestRunnerContainerNetworkLinker linker,
                             RunnerStatusService statuses,
                             RunnerUnitLogsService logsService) {
        this.compose = compose;
        this.linker = linker;
        this.statuses = statuses;
        this.logsService = logsService;
        this.definition = new LocalDockerRunnerDefinition(
                TYPE, List.of("docker"), "Local Docker Compose runner",
                new RunnerService() {
                    @Override
                    public RunnerCommandResult execute(Runner runner, RunnerCommand command) {
                        return LocalDockerRunner.this.execute(command);
                    }

                    @Override
                    public RunnerHealth health(Runner runner) {
                        return LocalDockerRunner.this.health();
                    }
                });
    }

    @Override
    public String getName() {
        return ID;
    }

    @Override
    public String getEndpoint() {
        return "";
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

    public RunnerCommandResult execute(RunnerCommand command) {
        return switch (command.getAction()) {
            case START -> start(command.getEcosystem());
            case STOP -> stop(command.getEcosystem());
            case STATUS -> status(command.getEcosystem());
            case LOGS -> logs(command);
            case ATTACH_TESTS -> attachTests(command.getEcosystem());
        };
    }

    public RunnerHealth health() {
        return new RunnerHealth(ID, TYPE, "UP", "");
    }

    private RunnerCommandResult start(String ecosystem) {
        ComposeResult result = compose.start(ecosystem);
        if (result.getExitCode() == 0) {
            linker.attach(ecosystem);
        }
        return new RunnerCommandResult(
                result.getExitCode() == 0,
                result.getExitCode(),
                result.getExitCode() == 0 ? "" : "docker compose start failed",
                result.getOutput(),
                null,
                null);
    }

    private RunnerCommandResult stop(String ecosystem) {
        ComposeResult result = compose.stop(ecosystem);
        return new RunnerCommandResult(
                result.getExitCode() == 0,
                result.getExitCode(),
                result.getExitCode() == 0 ? "" : "docker compose stop failed",
                result.getOutput(),
                null,
                null);
    }

    private RunnerCommandResult status(String ecosystem) {
        return new RunnerCommandResult(true, 0, "", List.of(), statuses.status(ecosystem), null);
    }

    private RunnerCommandResult logs(RunnerCommand command) {
        return new RunnerCommandResult(true, 0, "", List.of(), null,
                logsService.logs(command.getEcosystem(), command.getEcosystemUnit(), command.getTail()));
    }

    private RunnerCommandResult attachTests(String ecosystem) {
        linker.attach(ecosystem);
        return RunnerCommandResult.ok(List.of());
    }
}
