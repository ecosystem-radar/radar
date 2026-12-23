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

import lombok.NonNull;
import com.ecosystems.ground.model.Ground;
import com.radar.runner.backend.dockermac.dockercompose.model.ComposeExecutionResult;
import com.radar.runner.backend.dockermac.dockercompose.model.RuntimeContainer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/** Runs all Docker CLI operations used by the runner. */
@Component
public class DockerComposeService {

    private static final Logger log = LoggerFactory.getLogger(DockerComposeService.class);
    private static final Duration TIMEOUT = Duration.ofMinutes(15);
    private static final Duration FEATURE_TIMEOUT = Duration.ofMinutes(5);
    private static final int MAX_OUTPUT_LINES = 400;

    private final AtomicReference<Process> runningFeature = new AtomicReference<>();
    private volatile String runningFeatureContainer;

    public ComposeExecutionResult start(@NonNull Ground ground) {
        String projectName = projectName(ground);

        // The Compose file lives in the ground directory, so relative build paths
        // and bind mounts resolve against it by default.
        ComposeExecutionResult build = run(ground.getComposeFile(), projectName, "build");
        if (build.getExitCode() != 0) {
            return build;
        }
        return run(ground.getComposeFile(), projectName,
                "up", "-d", "--remove-orphans", "--wait", "--wait-timeout", "900");
    }

    public ComposeExecutionResult stop(@NonNull Ground ground) {
        return run(ground.getComposeFile(), projectName(ground), "down", "--remove-orphans");
    }

    private static String projectName(Ground ground) {
        return ground.getEcosystem() + "-ground";
    }

    public RuntimeContainer startRuntime(@NonNull String runId, @NonNull String network, @NonNull String image,
                                         int port, @NonNull String healthPath)
            throws IOException, InterruptedException {
        String name = "radar-runtime-" + runId;
        String alias = "radar-runtime";
        Process start = new ProcessBuilder("docker", "run", "-d", "--rm", "--name", name,
                "--network", network, "--network-alias", alias, image)
                .redirectErrorStream(true).start();
        String output = new String(start.getInputStream().readAllBytes());
        if (start.waitFor() != 0) {
            throw new IllegalStateException("cannot start runtime " + image + ": " + output);
        }
        waitHealthy(name, healthPath);
        log.info("runtime {} started as {} ({})", image, name, alias);
        return new RuntimeContainer(name, "http://" + alias + ":" + port);
    }

    public void stopRuntime(@NonNull RuntimeContainer runtime) {
        stopContainer(runtime.getName());
    }

    public void runFeatureContainer(@NonNull String runId, @NonNull String network, @NonNull Path work,
                                    @NonNull Path result, @NonNull Path steps, @NonNull Path libraries,
                                    @NonNull String featureId, @NonNull String branchId,
                                    @Nullable String runtimeUrl)
            throws IOException, InterruptedException {
        String container = "radar-feature-" + runId;
        Path containerLog = result.resolve("container.log");
        List<String> command = new ArrayList<>(List.of(
                "docker", "run", "--rm", "--name", container,
                "--network", network,
                "-v", work.toAbsolutePath() + ":/work",
                "-v", result.toAbsolutePath() + ":/result",
                "-v", steps.toAbsolutePath() + ":/steps:ro",
                "-v", libraries.toAbsolutePath() + ":/libraries:ro",
                "-e", "FEATURE=" + featureId,
                "-e", "BRANCH=" + branchId,
                "-e", "STEPS=/steps",
                "-e", "LIBRARIES=/libraries"));
        if (runtimeUrl != null && !runtimeUrl.isBlank()) {
            command.add("-e");
            command.add("RADAR_RUNTIME_URL=" + runtimeUrl);
        }
        command.add("radar-feature-executor:local");
        runningFeatureContainer = container;
        try {
            log.info("starting feature container for {} on {}: {}", featureId, network, container);
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(containerLog.toFile())
                    .start();
            runningFeature.set(process);
            boolean finished = process.waitFor(FEATURE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                stopContainer(container);
                throw new IllegalStateException("feature execution timed out; log: " + tail(containerLog));
            }
        } finally {
            runningFeature.set(null);
            runningFeatureContainer = null;
        }
    }

    public void abortFeature() {
        Process process = runningFeature.get();
        if (process != null) process.destroyForcibly();
        String container = runningFeatureContainer;
        if (container != null) stopContainer(container);
    }

    private void waitHealthy(String container, String health) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 60; attempt++) {
            Process inspect = new ProcessBuilder("docker", "inspect", "--format",
                    "{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}", container)
                    .redirectErrorStream(true).start();
            String status = new String(inspect.getInputStream().readAllBytes()).trim();
            inspect.waitFor();
            if ("healthy".equals(status) || "none".equals(status)) return;
            Thread.sleep(1000);
        }
        throw new IllegalStateException("runtime did not become healthy: " + container);
    }

    private void stopContainer(String name) {
        try {
            new ProcessBuilder("docker", "rm", "-f", name).redirectErrorStream(true).start().waitFor();
        } catch (Exception ignored) {
            // best effort cleanup
        }
    }

    private static String tail(Path path) {
        try {
            var lines = Files.readAllLines(path);
            return String.join("\n", lines.subList(Math.max(0, lines.size() - 20), lines.size()));
        } catch (IOException error) {
            return error.getMessage();
        }
    }


    private ComposeExecutionResult run(Path composeFile, String projectName, String... action) {
        List<String> command = new ArrayList<>(List.of(
                "docker", "compose",
                // Keep a stable project name. Without -p Compose derives it from the
                // directory, which can make different grounds collide.
                "-p", projectName,
                "-f", composeFile.toString()));
        command.addAll(List.of(action));
        return runCommand(command);
    }

    private ComposeExecutionResult runCommand(List<String> command) {
        log.info("Running {}", command);
        Path outputFile = null;
        try {
            outputFile = Files.createTempFile("docker-compose-", ".log");
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile())
                    .start();

            boolean finished = process.waitFor(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor();
            }

            List<String> output = readOutput(outputFile);
            if (!finished) {
                output.add("docker command timed out after " + TIMEOUT.toMinutes() + "m");
                return new ComposeExecutionResult(-1, output);
            }
            return new ComposeExecutionResult(process.exitValue(), output);
        } catch (Exception error) {
            throw new RuntimeException("cannot run docker command: " + error.getMessage(), error);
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

    private static List<String> readOutput(Path outputFile) throws IOException {
        List<String> lines = Files.readAllLines(outputFile).stream()
                .filter(line -> !line.isBlank())
                .collect(Collectors.toCollection(ArrayList::new));
        if (lines.size() > MAX_OUTPUT_LINES) {
            List<String> truncated = new ArrayList<>(lines.subList(0, MAX_OUTPUT_LINES));
            truncated.add("... output truncated ...");
            return truncated;
        }
        return lines;
    }
}
