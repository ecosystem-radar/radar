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
