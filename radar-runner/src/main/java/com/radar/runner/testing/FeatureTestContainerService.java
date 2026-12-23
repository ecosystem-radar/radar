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

package com.radar.runner.testing;

import lombok.NonNull;
import com.ecosystems.radar.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.runner.home.RunnerConfig;
import com.radar.runner.home.RunnerHome;
import com.radar.runner.home.RunnerPaths;
import com.radar.runner.testing.model.GroundSession;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Runs one feature in a disposable container attached to a ground network. */
@Service
@RequiredArgsConstructor
public class FeatureTestContainerService {

    private static final Logger log = LoggerFactory.getLogger(FeatureTestContainerService.class);
    private static final Duration TIMEOUT = Duration.ofMinutes(5);

    private final RunnerPaths paths;
    private final RunnerHome home;
    private final ObjectMapper json;
    private final ReentrantLock featureLock = new ReentrantLock();
    private final AtomicReference<Process> running = new AtomicReference<>();
    private final HttpClient http = HttpClient.newHttpClient();

    public JsonNode run(@NonNull GroundSession ground, @NonNull String branchId,
                        @NonNull String featureId) {
        if (!featureLock.tryLock()) {
            throw new IllegalStateException("another feature is already running");
        }
        try {
            return runFeature(ground, branchId, featureId);
        } finally {
            featureLock.unlock();
        }
    }

    private JsonNode runFeature(GroundSession ground, String branchId,
                                String featureId) {
        String runId = UUID.randomUUID().toString();
        String container = "radar-feature-" + runId;
        Path runRoot = paths.getTempDirectory().resolve("features");
        Path work = runRoot.resolve("work");
        Path result = runRoot.resolve("result");
        RuntimeHandle runtime = null;
        try {
            delete(runRoot);
            ProjectRepository workProjects = new ProjectRepository(work.resolve("projects"));
            String featureProjectId = workProjects.projectId(featureId);
            workProjects.createBranchRoot(featureProjectId, branchId);
            Path featureFile = workProjects.file(featureId, branchId);
            Path resourceDir = workProjects.file("/" + featureProjectId + "/tests/resources", branchId);
            Files.createDirectories(featureFile.getParent());
            Files.createDirectories(resourceDir);
            Files.createDirectories(result);
            downloadFeature(featureId, branchId, featureFile, featureProjectId, resourceDir);

            runtime = startRuntime(featureFile, ground.getNetwork(), runId);

            List<String> command = new ArrayList<>(List.of(
                    "docker", "run", "--rm", "--name", container,
                    "--network", ground.getNetwork(),
                    "-v", work.toAbsolutePath() + ":/work",
                    "-v", result.toAbsolutePath() + ":/result",
                    "-v", paths.getCacheDirectory().resolve("steps").toAbsolutePath() + ":/steps:ro",
                    "-v", paths.getCacheDirectory().resolve("libraries").toAbsolutePath() + ":/libraries:ro",
                    "-e", "FEATURE=" + featureId,
                    "-e", "BRANCH=" + branchId,
                    "-e", "STEPS=/steps",
                    "-e", "LIBRARIES=/libraries"));
            if (runtime != null) {
                command.add("-e");
                command.add("RADAR_RUNTIME_URL=" + runtime.url());
            }
            command.add("radar-feature-executor:local");
            log.info("starting feature container for {} on {}: {}", featureId, ground.getNetwork(), container);
            Path containerLog = result.resolve("container.log");
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(containerLog.toFile())
                    .start();
            running.set(process);
            boolean finished = process.waitFor(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                new ProcessBuilder("docker", "rm", "-f", container).redirectErrorStream(true).start();
                throw new IllegalStateException("feature execution timed out; log: " + tail(containerLog));
            }
            Path resultFile = result.resolve("result.json");
            if (!Files.isRegularFile(resultFile)) {
                throw new IllegalStateException("feature executor did not write result.json");
            }
            return json.readTree(Files.readString(resultFile));
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("feature container failed: " + error.getMessage(), error);
        } finally {
            running.set(null);
            if (runtime != null) stopRuntime(runtime);
            try { delete(runRoot); } catch (IOException ignored) { }
        }
    }

    private RuntimeHandle startRuntime(Path featureFile, String network, String runId)
            throws IOException, InterruptedException {
        if (!Files.isRegularFile(featureFile)) return null;
        String image = null;
        for (String line : Files.readAllLines(featureFile)) {
            String trimmed = line.trim();
            if (trimmed.toLowerCase().startsWith("runtime:")) {
                image = trimmed.substring(trimmed.indexOf(':') + 1).trim();
                break;
            }
        }
        if (image == null || image.isBlank()) return null;

        JsonNode catalog = json.readTree(Files.readString(
                paths.getCacheDirectory().resolve("runtimes").resolve("catalog.json")));
        JsonNode entry = null;
        String runtimeName = image;
        String runtimeVersion = null;
        int at = image.indexOf('@');
        if (at > 0) {
            runtimeName = image.substring(0, at);
            runtimeVersion = image.substring(at + 1);
        }
        for (JsonNode candidate : catalog.path("runtimes")) {
            boolean nameMatches = runtimeName.equals(candidate.path("name").asText());
            boolean versionMatches = runtimeVersion == null || runtimeVersion.equals(candidate.path("version").asText());
            if (nameMatches && versionMatches) {
                entry = candidate;
                image = candidate.path("image").asText();
                break;
            }
        }
        if (entry == null) throw new IllegalStateException("unknown runtime: " + image);
        int port = entry.path("port").asInt(8000);
        String health = entry.path("healthPath").asText("/health");
        String name = "radar-runtime-" + runId;
        String alias = "radar-runtime";
        Process start = new ProcessBuilder("docker", "run", "-d", "--rm", "--name", name,
                "--network", network, "--network-alias", alias, image)
                .redirectErrorStream(true).start();
        String output = new String(start.getInputStream().readAllBytes());
        if (start.waitFor() != 0) throw new IllegalStateException("cannot start runtime " + image + ": " + output);
        waitHealthy(name, port, health);
        log.info("runtime {} started as {} ({})", image, name, alias);
        return new RuntimeHandle(name, "http://" + alias + ":" + port);
    }

    private void waitHealthy(String container, int port, String health) throws IOException, InterruptedException {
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

    private void stopRuntime(RuntimeHandle runtime) {
        try {
            new ProcessBuilder("docker", "rm", "-f", runtime.name()).redirectErrorStream(true).start().waitFor();
        } catch (Exception ignored) {
        }
    }

    private record RuntimeHandle(String name, String url) {
    }

    private void downloadFeature(String featureId, String branchId, Path target, String projectId, Path resourceRoot)
            throws IOException, InterruptedException {
        RunnerConfig config = home.getConfig();
        String centralUrl = config.getCentralUrl();
        String source = get(centralUrl + "/api/feature/source?featureId=" + encode(featureId)
                + "&branchId=" + encode(branchId));
        JsonNode sourceJson = json.readTree(source);
        Files.writeString(target, sourceJson.path("content").asText(""));

        String resourceRootId = "/" + projectId + "/tests/resources";
        String resources = get(centralUrl + "/api/project-resources?resourceId=" + encode(resourceRootId)
                + "&branchId=" + encode(branchId));
        for (JsonNode entry : json.readTree(resources)) {
            if (!entry.path("editable").asBoolean(false)) continue;
            String path = entry.path("path").asText("");
            if (path.isBlank()) continue;
            Path file = resourceRoot.resolve(path).normalize();
            if (!file.startsWith(resourceRoot)) continue;
            String resourceId = entry.path("resourceId").asText(resourceRootId + "/" + path);
            String content = json.readTree(get(centralUrl + "/api/project-resources/file?resourceId="
                    + encode(resourceId) + "&branchId=" + encode(branchId))).path("content").asText("");
            Files.createDirectories(file.getParent());
            Files.writeString(file, content);
        }
        log.info("downloaded feature {} and resources for {}", featureId, projectId);
    }

    private String get(String url) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException(url + " returned " + response.statusCode());
        return response.body();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String tail(Path path) {
        try {
            var lines = Files.readAllLines(path);
            return String.join("\n", lines.subList(Math.max(0, lines.size() - 20), lines.size()));
        } catch (IOException error) {
            return error.getMessage();
        }
    }

    public void abortAll() {
        Process process = running.get();
        if (process != null) {
            process.destroyForcibly();
        }
    }

    private static void delete(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
