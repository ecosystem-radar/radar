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

package com.radar.runner.runner;

import com.ecosystems.orchestrator.runners.model.Runner;
import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.model.RunnerHealth;
import com.ecosystems.orchestrator.runners.service.RunnerService;
import com.radar.runner.backend.dockermac.containerlogs.service.RunnerUnitLogsService;
import com.radar.runner.render.GroundRenderer;
import com.radar.runner.backend.dockermac.dockercompose.model.ComposeResult;
import com.radar.runner.backend.dockermac.dockercompose.service.DockerComposeService;
import com.radar.runner.backend.dockermac.dockercompose.service.TestRunnerContainerNetworkLinker;
import com.radar.runner.backend.dockermac.groundstatus.service.RunnerStatusService;
import com.radar.runner.runner.model.LocalDockerRunnerDefinition;
import java.util.List;
import org.springframework.stereotype.Service;

/** Creates the local Docker runner and executes its commands. */
@Service
public class LocalDockerRunnerService implements RunnerService {

    private final DockerComposeService compose;
    private final TestRunnerContainerNetworkLinker linker;
    private final RunnerStatusService statuses;
    private final RunnerUnitLogsService logsService;
    private final GroundRenderer renderer;
    private final LocalDockerRunner runner;

    public LocalDockerRunnerService(DockerComposeService compose,
                                    TestRunnerContainerNetworkLinker linker,
                                    RunnerStatusService statuses,
                                    RunnerUnitLogsService logsService,
                                    GroundRenderer renderer) {
        this.compose = compose;
        this.renderer = renderer;
        this.linker = linker;
        this.statuses = statuses;
        this.logsService = logsService;
        this.runner = new LocalDockerRunner("",
                new LocalDockerRunnerDefinition(
                        LocalDockerRunner.TYPE, List.of("docker"), "Local Docker Compose runner",
                        this));
    }

    public LocalDockerRunner runner() {
        return runner;
    }

    @Override
    public RunnerCommandResult execute(Runner runner, RunnerCommand command) {
        return switch (command.getAction()) {
            case START -> startCommand(command.getEcosystemId());
            case STOP -> stop(ecosystemName(command.getEcosystemId()));
            case STATUS -> status(ecosystemName(command.getEcosystemId()));
            case LOGS -> logs(command);
            case ATTACH_TESTS -> attachTests(ecosystemName(command.getEcosystemId()));
        };
    }

    @Override
    public RunnerHealth health(Runner runner) {
        return new RunnerHealth(LocalDockerRunner.ID, LocalDockerRunner.TYPE, "UP", "");
    }

    private RunnerCommandResult startCommand(String ecosystemId) {
        String ecosystem = ecosystemName(ecosystemId);
        renderer.render(ecosystemId);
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
                logsService.logs(ecosystemName(command.getEcosystemId()), command.getEcosystemUnit(), command.getTail()));
    }

    private RunnerCommandResult attachTests(String ecosystem) {
        linker.attach(ecosystem);
        return RunnerCommandResult.ok(List.of());
    }

    private static String ecosystemName(String ecosystemId) {
        String file = ecosystemId.substring(ecosystemId.lastIndexOf('/') + 1);
        return file.endsWith(".json") ? file.substring(0, file.length() - 5) : file;
    }
}
