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

package com.dockerconsole.groundlifecycle.service;

import com.dockerconsole.dockercompose.model.ComposeResult;
import com.dockerconsole.dockercompose.service.DockerComposeService;
import com.dockerconsole.dockercompose.service.TestRunnerContainerNetworkLinker;
import com.dockerconsole.groundlifecycle.model.LifecycleActionResult;
import com.dockerconsole.groundstate.service.GroundStateService;
import com.dockerconsole.groundstatus.model.GroundStatus;
import com.dockerconsole.groundstatus.service.GroundStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Starts and stops a generated ground through docker compose. */
@Service
public class GroundLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(GroundLifecycleService.class);

    private final DockerComposeService dockerComposeService;
    private final GroundStateService groundStateService;
    private final GroundStatusService statusService;
    private final TestRunnerContainerNetworkLinker testRunnerLinker;

    public GroundLifecycleService(DockerComposeService dockerComposeService,
                                  GroundStateService groundStateService,
                                  GroundStatusService statusService,
                                  TestRunnerContainerNetworkLinker testRunnerLinker) {
        this.dockerComposeService = dockerComposeService;
        this.groundStateService = groundStateService;
        this.statusService = statusService;
        this.testRunnerLinker = testRunnerLinker;
    }

    public synchronized LifecycleActionResult start(String ecosystem) {
        groundStateService.starting(ecosystem);
        try {
            ComposeResult result = dockerComposeService.start(ecosystem);
            if (result.getExitCode() == 0) {
                groundStateService.up(ecosystem);
                testRunnerLinker.attach(ecosystem);
            } else {
                groundStateService.failed(ecosystem,
                        "docker compose start failed with exit code " + result.getExitCode());
            }
            logStatus(ecosystem, result.getExitCode() == 0);
            return lifecycleActionResult(ecosystem, "start", result);
        } catch (RuntimeException e) {
            groundStateService.failed(ecosystem, e.getMessage());
            throw e;
        }
    }

    public synchronized LifecycleActionResult stop(String ecosystem) {
        try {
            ComposeResult result = dockerComposeService.stop(ecosystem);
            if (result.getExitCode() == 0) {
                groundStateService.stopped(ecosystem);
            } else {
                groundStateService.failed(ecosystem,
                        "docker compose stop failed with exit code " + result.getExitCode());
            }
            return lifecycleActionResult(ecosystem, "stop", result);
        } catch (RuntimeException e) {
            groundStateService.failed(ecosystem, e.getMessage());
            throw e;
        }
    }

    /** Best-effort network attachment used by the scenario UI before DB/Kafka tests. */
    public synchronized void attachTests(String ecosystem) {
        testRunnerLinker.attach(ecosystem);
    }

    private LifecycleActionResult lifecycleActionResult(String ecosystem, String action,
                                                        ComposeResult result) {
        log.info("docker compose {} for ecosystem {} exited with {}",
                action, ecosystem, result.getExitCode());
        return new LifecycleActionResult(
                ecosystem,
                action,
                result.getExitCode(),
                result.getOutput());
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
        } catch (RuntimeException e) {
            log.warn("cannot read component status for {}: {}", ecosystem, e.getMessage());
        }
    }
}
