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

package com.ecosystems.orchestrator.ground.service;

import com.ecosystems.orchestrator.ground.model.GroundStatus;
import com.ecosystems.orchestrator.ground.model.LifecycleActionResult;
import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.service.RunnersRegistry;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class GroundLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(GroundLifecycleService.class);

    private final RunnersRegistry runners;
    private final GroundStateService state;
    private final GroundStatusService statusService;

    public GroundLifecycleService(RunnersRegistry runners,
                                  GroundStateService state,
                                  GroundStatusService statusService) {
        this.runners = runners;
        this.state = state;
        this.statusService = statusService;
    }

    public synchronized LifecycleActionResult start(String ecosystem) {
        state.starting(ecosystem);
        try {
            RunnerCommandResult result = runners.execute(RunnerCommand.start(ecosystem));
            if (result.isSuccess()) {
                state.up(ecosystem);
            } else {
                state.failed(ecosystem, result.getMessage());
            }
            logStatus(ecosystem, result.isSuccess());
            return action(ecosystem, "start", result);
        } catch (RuntimeException error) {
            state.failed(ecosystem, error.getMessage());
            throw error;
        }
    }

    public synchronized LifecycleActionResult stop(String ecosystem) {
        state.stopping(ecosystem);
        try {
            RunnerCommandResult result = runners.execute(RunnerCommand.stop(ecosystem));
            if (result.isSuccess()) {
                state.stopped(ecosystem);
            } else {
                state.failed(ecosystem, result.getMessage());
            }
            return action(ecosystem, "stop", result);
        } catch (RuntimeException error) {
            state.failed(ecosystem, error.getMessage());
            throw error;
        }
    }

    public synchronized void attachTests(String ecosystem) {
        RunnerCommandResult result = runners.execute(RunnerCommand.attachTests(ecosystem));
        if (!result.isSuccess()) {
            throw new IllegalStateException(result.getMessage());
        }
    }

    private static LifecycleActionResult action(String ecosystem, String action,
                                                RunnerCommandResult result) {
        return new LifecycleActionResult(
                ecosystem,
                action,
                result.getExitCode(),
                result.getOutput() == null ? List.of() : result.getOutput());
    }

    private void logStatus(String ecosystem, boolean success) {
        try {
            GroundStatus status = statusService.status(ecosystem);
            String table = status.getTable().replaceAll("\u001B\\[[0-9;]*m", "");
            String message = "component status for " + ecosystem
                    + " — elapsed " + status.getElapsed() + ", up in " + status.getUpIn() + ":\n" + table;
            if (success) {
                log.info(message);
            } else {
                log.warn(message);
            }
        } catch (RuntimeException error) {
            log.warn("cannot read component status for {}: {}", ecosystem, error.getMessage());
        }
    }
}
