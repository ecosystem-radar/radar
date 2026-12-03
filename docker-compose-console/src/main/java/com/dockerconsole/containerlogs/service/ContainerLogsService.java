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

package com.dockerconsole.containerlogs.service;

import com.dockerconsole.containerlogs.model.ContainerLogs;
import com.dockerconsole.groundstatus.model.ComponentStatus;
import com.dockerconsole.groundstatus.model.GroundStatus;
import com.dockerconsole.groundstatus.service.GroundStatusService;
import com.dockerconsole.groundlifecycle.exceptions.ContainerNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/** Reads the recent Docker logs of one container in a generated ground. */
@Service
public class ContainerLogsService {

    private static final int DEFAULT_TAIL = 250;
    private static final int MAX_TAIL = 1000;
    private static final int MAX_OUTPUT_CHARS = 300_000;
    private static final long DOCKER_LOGS_TIMEOUT_SECONDS = 10;

    private final GroundStatusService statusService;

    public ContainerLogsService(GroundStatusService statusService) {
        this.statusService = statusService;
    }

    public ContainerLogs logs(String ecosystem, String container, int requestedTail) {
        if (container == null || container.isBlank()) {
            throw new ContainerNotFoundException("container name is required");
        }
        GroundStatus status = statusService.status(ecosystem);
        ComponentStatus target = status.getComponents().stream()
                .filter(candidate -> container.equals(candidate.getName()))
                .findFirst()
                .orElseThrow(() -> new ContainerNotFoundException(
                        "container \"" + container + "\" not found in ecosystem " + ecosystem));

        int tail = Math.max(20, Math.min(MAX_TAIL,
                requestedTail <= 0 ? DEFAULT_TAIL : requestedTail));
        String logs = readLogs(target.getContainer(), tail);
        boolean truncated = logs.length() > MAX_OUTPUT_CHARS;
        if (truncated) {
            logs = logs.substring(logs.length() - MAX_OUTPUT_CHARS);
        }
        return new ContainerLogs(
                ecosystem,
                target.getName(),
                target.getKind(),
                target.getContainer(),
                target.getState(),
                target.getHealth(),
                target.getStatus(),
                target.getElapsed(),
                target.getUpIn(),
                tail,
                truncated,
                logs,
                Instant.now().toString());
    }

    private String readLogs(String container, int tail) {
        try {
            Process process = new ProcessBuilder(
                    "docker", "logs", "--tail", String.valueOf(tail), "--timestamps", container)
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(DOCKER_LOGS_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor();
                throw new IllegalStateException("docker logs timed out for " + container);
            }
            String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            text = stripAnsi(text).stripTrailing();
            if (process.exitValue() != 0) {
                String reason = text.isBlank() ? "container may not exist" : text;
                throw new IllegalStateException("cannot read logs for " + container + ": " + reason);
            }
            return text;
        } catch (IOException e) {
            throw new IllegalStateException("cannot run docker logs for " + container + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("docker logs interrupted for " + container, e);
        }
    }

    private static String stripAnsi(String text) {
        return text.replaceAll("\u001B\\[[0-9;?]*[A-Za-z]", "");
    }
}
