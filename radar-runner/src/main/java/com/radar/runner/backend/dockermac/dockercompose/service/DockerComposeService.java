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
import com.radar.runner.config.LocalRunnerProperties;
import com.radar.runner.backend.dockermac.dockercompose.model.ComposeExecutionResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Thin synchronous wrapper around docker compose. */
@Component
public class DockerComposeService {

    private static final Logger log = LoggerFactory.getLogger(DockerComposeService.class);
    private static final Duration TIMEOUT = Duration.ofMinutes(15);
    private static final int MAX_OUTPUT_LINES = 400;

    private final Path groundRoot;
    private final HostMountResolver hostMountResolver;

    public DockerComposeService(@NonNull LocalRunnerProperties properties,
                                @NonNull HostMountResolver hostMountResolver) {
        this.groundRoot = properties.getGroundDirectory().toAbsolutePath().normalize();
        this.hostMountResolver = hostMountResolver;
    }

    public ComposeExecutionResult start(@NonNull String ecosystem) {
        Path composeFile = composeFile(ecosystem);
        String projectName = projectName(ecosystem);

        // Build runs inside the console container, so build contexts must resolve
        // against the container path where the ground is mounted.
        ComposeExecutionResult build = run(composeFile, composeFile.getParent(), projectName, "build");
        if (build.getExitCode() != 0) {
            return build;
        }
        return run(composeFile, projectDirectory(ecosystem), projectName,
                "up", "-d", "--remove-orphans", "--wait", "--wait-timeout", "900");
    }

    public ComposeExecutionResult stop(@NonNull String ecosystem) {
        return run(composeFile(ecosystem), projectDirectory(ecosystem), projectName(ecosystem),
                "down", "--remove-orphans");
    }

    private Path composeFile(String ecosystem) {
        return groundRoot.resolve(ecosystem).resolve("docker-compose.yml");
    }

    private Path projectDirectory(String ecosystem) {
        return hostMountResolver.hostGroundDirectory().resolve(ecosystem);
    }

    private static String projectName(String ecosystem) {
        return ecosystem + "-ground";
    }

    private ComposeExecutionResult run(Path composeFile, Path projectDirectory, String projectName,
                              String... action) {
        List<String> command = new ArrayList<>(List.of(
                "docker", "compose",
                // Bind mounts are host paths. The console sees the ground under
                // /ground, but Compose must resolve relative paths against the host
                // ground directory so generated volumes point at real host files.
                "--project-directory", projectDirectory.toString(),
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
