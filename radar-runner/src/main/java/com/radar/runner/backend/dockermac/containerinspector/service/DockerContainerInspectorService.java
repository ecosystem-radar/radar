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

package com.radar.runner.backend.dockermac.containerinspector.service;

import com.radar.runner.backend.dockermac.containerinspector.model.ContainerInfo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/** Reads a container's Docker state, health and image architecture. */
@Service
public class DockerContainerInspectorService {

    private final Map<String, String> architectureByImageId = new ConcurrentHashMap<>();

    public ContainerInfo inspect(String containerName) {
        try {
            Process process = new ProcessBuilder("docker", "inspect", "--format",
                    "{{.State.Status}}|{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}|{{.Config.Image}}|{{.Image}}",
                    containerName)
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(5, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor();
                return null;
            }
            String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.exitValue() != 0 || text.isEmpty()) {
                return null;
            }
            String[] parts = text.split("\\|", -1);
            String image = parts.length > 2 ? parts[2] : "";
            String imageId = parts.length > 3 ? parts[3] : "";
            String architecture = imageId.isBlank() ? "unknown" : architecture(imageId);
            return new ContainerInfo(
                    parts[0],
                    parts.length > 1 ? parts[1] : "none",
                    image.isBlank() ? "unknown" : image,
                    architecture);
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    public java.util.List<GroundContainer> groundContainers(String ecosystem) {
        java.util.List<GroundContainer> result = new java.util.ArrayList<>();
        try {
            Process list = new ProcessBuilder("docker", "ps", "-a",
                    "--filter", "label=com.docker.compose.project=" + ecosystem + "-ground",
                    "--format", "{{.Names}}")
                    .redirectErrorStream(true).start();
            if (!list.waitFor(10, TimeUnit.SECONDS) || list.exitValue() != 0) {
                list.destroyForcibly();
                return result;
            }
            for (String name : new String(list.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                    .split("\\R")) {
                if (name.isBlank()) continue;
                ContainerInfo info = inspect(name);
                if (info == null) continue;
                String type = label(name, "radar.unit.type");
                boolean healthchecked = Boolean.parseBoolean(label(name, "radar.unit.healthchecked"));
                result.add(new GroundContainer(name, type, info.getState(), info.getHealth(),
                        info.getImage(), info.getArchitecture(), healthchecked));
            }
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
        }
        return result;
    }

    private String label(String container, String name) {
        try {
            Process process = new ProcessBuilder("docker", "inspect", "--format",
                    "{{index .Config.Labels \"" + name + "\"}}", container)
                    .redirectErrorStream(true).start();
            if (!process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() != 0) {
                process.destroyForcibly();
                return "";
            }
            return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            return "";
        }
    }

    public record GroundContainer(String name, String type, String state, String health,
                                  String image, String architecture, boolean healthchecked) {
    }

    private String architecture(String imageId) {
        return architectureByImageId.computeIfAbsent(imageId, id -> {
            try {
                Process process = new ProcessBuilder("docker", "image", "inspect", "--format",
                        "{{.Architecture}}", id)
                        .redirectErrorStream(true)
                        .start();
                boolean finished = process.waitFor(5, TimeUnit.SECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    process.waitFor();
                    return "unknown";
                }
                String architecture = new String(process.getInputStream().readAllBytes(),
                        StandardCharsets.UTF_8).trim();
                return process.exitValue() == 0 && !architecture.isBlank()
                        ? architecture : "unknown";
            } catch (IOException e) {
                return "unknown";
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "unknown";
            }
        });
    }
}
