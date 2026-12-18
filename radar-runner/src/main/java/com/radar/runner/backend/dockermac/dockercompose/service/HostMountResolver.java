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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Finds the host path that is bind-mounted onto the launcher's ground
 * directory. The generated compose files use paths relative to the ground
 * directory; Docker Compose must resolve them against the host path because the
 * Docker daemon runs on the host, not inside the launcher container.
 *
 * <p>Resolution order:</p>
 * <ol>
 *   <li>{@code LOCAL_RUNNER_HOST_GROUND_DIRECTORY}, when explicitly configured;</li>
 *   <li>the launcher container's own mount point, discovered with
 *       {@code docker inspect};</li>
 *   <li>the in-container ground directory as a last resort.</li>
 * </ol>
 */
@Component
public class HostMountResolver {

    private static final Logger log = LoggerFactory.getLogger(HostMountResolver.class);
    private static final Duration INSPECT_TIMEOUT = Duration.ofSeconds(5);

    private final Path containerGroundDirectory;
    private final Path configuredHostDirectory;
    private final ObjectMapper mapper;
    private volatile Path cached;

    public HostMountResolver(@NonNull LocalRunnerProperties properties, @NonNull ObjectMapper mapper) {
        this.containerGroundDirectory = properties.getGroundDirectory().toAbsolutePath().normalize();
        this.configuredHostDirectory = properties.getHostGroundDirectory() == null
                ? null
                : properties.getHostGroundDirectory().toAbsolutePath().normalize();
        this.mapper = mapper;
    }

    public Path hostGroundDirectory() {
        Path resolved = cached;
        if (resolved == null) {
            synchronized (this) {
                resolved = cached;
                if (resolved == null) {
                    resolved = resolve();
                    cached = resolved;
                }
            }
        }
        return resolved;
    }

    private Path resolve() {
        if (configuredHostDirectory != null) {
            log.info("Using configured host ground directory: {}", configuredHostDirectory);
            return configuredHostDirectory;
        }

        Optional<Path> mounted = inspectOwnMount();
        if (mounted.isPresent()) {
            log.info("Resolved host ground directory from the launcher mount: {}", mounted.get());
            return mounted.get();
        }

        log.warn("Could not discover the host ground directory; falling back to {}. "
                + "Set LOCAL_RUNNER_HOST_GROUND_DIRECTORY when running outside Docker.",
                containerGroundDirectory);
        return containerGroundDirectory;
    }

    private Optional<Path> inspectOwnMount() {
        String hostname = System.getenv("HOSTNAME");
        if (hostname == null || hostname.isBlank()) {
            try {
                hostname = Files.readString(Path.of("/etc/hostname"), StandardCharsets.UTF_8).trim();
            } catch (IOException e) {
                return Optional.empty();
            }
        }
        if (hostname.isBlank()) {
            return Optional.empty();
        }

        Path outputFile = null;
        try {
            outputFile = Files.createTempFile("docker-inspect-", ".json");
            Process process = new ProcessBuilder(
                    "docker", "inspect", "--format", "{{json .Mounts}}", hostname)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile())
                    .start();

            if (!process.waitFor(INSPECT_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                process.waitFor();
                return Optional.empty();
            }
            if (process.exitValue() != 0) {
                log.debug("docker inspect exited with {}", process.exitValue());
                return Optional.empty();
            }

            JsonNode mounts = mapper.readTree(Files.readString(outputFile, StandardCharsets.UTF_8));
            for (JsonNode mount : mounts) {
                String destination = mount.path("Destination").asText();
                String source = mount.path("Source").asText("");
                if (containerGroundDirectory.toString().equals(destination) && !source.isBlank()) {
                    return Optional.of(Path.of(source).toAbsolutePath().normalize());
                }
            }
        } catch (IOException e) {
            log.debug("Cannot inspect the launcher container mounts: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (outputFile != null) {
                try {
                    Files.deleteIfExists(outputFile);
                } catch (IOException ignored) {
                    // best effort
                }
            }
        }
        return Optional.empty();
    }
}
