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

package com.radar.runner.backend.dockermac.dockercompose.service;

import com.radar.runner.config.LocalRunnerProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Best-effort link between the radar test runner and a freshly started ground
 * network. The frontend runs database/Kafka scenarios without shell access, so
 * the runner must be able to resolve ground service names.
 */
@Component
public class TestRunnerContainerNetworkLinker {

    private static final Logger log = LoggerFactory.getLogger(TestRunnerContainerNetworkLinker.class);
    private static final long TIMEOUT_SECONDS = 20;

    private void disconnectOtherGroundNetworks(String container, String keep) {
        String output = docker(List.of("inspect", container, "--format",
                "{{range $name, $value := .NetworkSettings.Networks}}{{$name}}\n{{end}}"));
        if (output == null || output.isBlank()) {
            return;
        }
        for (String value : output.split("\n")) {
            String name = value.trim();
            if (name.endsWith("-ground_default") && !name.equals(keep)) {
                docker(List.of("network", "disconnect", name, container));
                log.info("Unlinked test runner {} from stale ground network {}", container, name);
            }
        }
    }

    private String docker(List<String> arguments) {
        List<String> command = new ArrayList<>();
        command.add("docker");
        command.addAll(arguments);
        try {
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor();
                return null;
            }
            return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            log.warn("docker {} failed: {}", String.join(" ", arguments), error.getMessage());
            return null;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private final LocalRunnerProperties properties;

    public TestRunnerContainerNetworkLinker(LocalRunnerProperties properties) {
        this.properties = properties;
    }

    public void attach(String ecosystem) {
        String container = properties.getTestRunnerContainer();
        if (container == null || container.isBlank()) {
            return;
        }
        String network = ecosystem + "-ground_default";
        disconnectOtherGroundNetworks(container, network);
        Path outputFile = null;
        try {
            outputFile = Files.createTempFile("test-runner-link-", ".log");
            Process process = new ProcessBuilder(
                    List.of("docker", "network", "connect", network, container))
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile())
                    .start();
            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor();
                log.warn("timed out linking {} to {}", container, network);
                return;
            }
            String output = Files.readString(outputFile, StandardCharsets.UTF_8).trim();
            if (process.exitValue() == 0) {
                log.info("Linked test runner {} to ground network {}", container, network);
                Thread.sleep(2000);
            } else if (output.toLowerCase().contains("already exists")) {
                log.info("Test runner {} is already linked to {}", container, network);
            } else {
                log.warn("Could not link test runner {} to {}: {}", container, network, output);
            }
        } catch (IOException e) {
            log.warn("Could not link test runner {} to {}: {}", container, network, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while linking test runner {}", container);
        } finally {
            if (outputFile != null) {
                try {
                    Files.deleteIfExists(outputFile);
                } catch (IOException ignored) {
                    // best effort
                }
            }
        }
    }
}
