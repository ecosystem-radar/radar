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

package com.radar.runner.backend.dockermac.containerlogs.service;

import com.ecosystems.orchestrator.ground.model.UnitLogs;
import com.ecosystems.orchestrator.runners.model.RunnerComponent;
import com.ecosystems.orchestrator.runners.model.RunnerGroundStatus;
import com.radar.runner.backend.dockermac.groundstatus.service.RunnerStatusService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RunnerUnitLogsService {

    private static final int DEFAULT_TAIL = 250;
    private static final int MAX_TAIL = 1000;
    private static final int MAX_OUTPUT_CHARS = 300_000;
    private static final long DOCKER_LOGS_TIMEOUT_SECONDS = 10;

    private final RunnerStatusService statusService;

    public UnitLogs logs(String ecosystem, String ecosystemUnit, int requestedTail) {
        RunnerGroundStatus status = statusService.status(ecosystem);
        RunnerComponent target = status.getComponents().stream()
                .filter(candidate -> ecosystemUnit.equals(candidate.getName()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "unit \"" + ecosystemUnit + "\" not found in ecosystem " + ecosystem));

        int tail = Math.max(20, Math.min(MAX_TAIL,
                requestedTail <= 0 ? DEFAULT_TAIL : requestedTail));
        String logs = readLogs(target.getRuntimeId(), tail);
        boolean truncated = logs.length() > MAX_OUTPUT_CHARS;
        if (truncated) {
            logs = logs.substring(logs.length() - MAX_OUTPUT_CHARS);
        }
        return new UnitLogs(
                ecosystem,
                target.getName(),
                target.getKind(),
                target.getRuntimeId(),
                target.getState(),
                target.getHealth(),
                null,
                null,
                null,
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
        } catch (IOException error) {
            throw new IllegalStateException("cannot run docker logs for " + container + ": "
                    + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("docker logs interrupted for " + container, error);
        }
    }

    private static String stripAnsi(String text) {
        return text.replaceAll("\u001B\\[[0-9;?]*[A-Za-z]", "");
    }
}
