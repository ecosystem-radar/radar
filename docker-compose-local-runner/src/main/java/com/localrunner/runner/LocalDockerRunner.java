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

import com.ecosystems.orchestrator.runner.Runner;
import com.ecosystems.orchestrator.runner.model.RunnerCommand;
import com.ecosystems.orchestrator.runner.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runner.model.RunnerHealth;
import com.localrunner.containerlogs.service.RunnerUnitLogsService;
import com.localrunner.dockercompose.model.ComposeResult;
import com.localrunner.dockercompose.service.DockerComposeService;
import com.localrunner.dockercompose.service.TestRunnerContainerNetworkLinker;
import com.localrunner.groundstatus.service.RunnerStatusService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LocalDockerRunner implements Runner {

    public static final String ID = "local-docker";
    public static final String TYPE = "local-docker";

    private final DockerComposeService compose;
    private final TestRunnerContainerNetworkLinker linker;
    private final RunnerStatusService statuses;
    private final RunnerUnitLogsService logsService;

    public String id() {
        return ID;
    }

    public String type() {
        return TYPE;
    }

    @Override
    public RunnerCommandResult execute(RunnerCommand command) {
        return switch (command.getAction()) {
            case START -> start(command.getEcosystem());
            case STOP -> stop(command.getEcosystem());
            case STATUS -> status(command.getEcosystem());
            case LOGS -> logs(command);
            case ATTACH_TESTS -> attachTests(command.getEcosystem());
        };
    }

    @Override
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
