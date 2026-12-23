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

package com.radar.runner.render;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.runner.home.RunnerConfig;
import com.radar.runner.home.RunnerHome;
import com.radar.runner.home.RunnerPaths;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Downloads an ecosystem source and its resources through the ecosystem REST API. */
@Service
@RequiredArgsConstructor
public class EcosystemRestClient {

    private static final Logger log = LoggerFactory.getLogger(EcosystemRestClient.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final RunnerPaths paths;
    private final RunnerHome home;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    public Downloaded download(String ecosystemId, String branchId) {
        RunnerConfig config = home.getConfig();
        if (config == null) config = home.initialize();
        String ecosystemUrl = config.getCentralUrl();
        String file = ecosystemId.substring(ecosystemId.lastIndexOf('/') + 1);
        String name = file.endsWith(".json") ? file.substring(0, file.length() - 5) : file;
        Path root = paths.getTempDirectory().resolve("ecosystems")
                .resolve(branchId == null || branchId.isBlank() ? "default" : branchId)
                .resolve(name).normalize();
        String normalizedId = ecosystemId.startsWith("/") ? ecosystemId.substring(1) : ecosystemId;
        String projectId = normalizedId.contains("/") ? normalizedId.substring(0, normalizedId.indexOf('/')) : "unknown";
        try {
            delete(root);
            Files.createDirectories(root.resolve("resources"));
            String sourceResponse = get(ecosystemUrl + "/api/ecosystems/source?ecosystemId=" + encode(ecosystemId)
                    + (branchId == null || branchId.isBlank() ? "" : "&branchId=" + encode(branchId)));
            JsonNode sourceJson = json.readTree(sourceResponse);
            String source = sourceJson.path("content").asText("");
            Files.writeString(root.resolve(name + ".json"), source);

            String resourceRoot = "/" + projectId + "/ecosystems/resources";
            String resourcesResponse = get(ecosystemUrl + "/api/project-resources?resourceId=" + encode(resourceRoot)
                    + (branchId == null || branchId.isBlank() ? "" : "&branchId=" + encode(branchId)));
            JsonNode resourcesJson = json.readTree(resourcesResponse);
            int downloaded = 0;
            long bytes = source.getBytes(StandardCharsets.UTF_8).length;
            List<JsonNode> entries = new ArrayList<>();
            resourcesJson.forEach(entries::add);
            for (JsonNode entry : entries) {
                if (!entry.path("editable").asBoolean(false)) continue;
                String path = entry.path("path").asText("");
                if (path.isBlank()) continue;
                Path target = root.resolve("resources").resolve(path).normalize();
                if (!target.startsWith(root.resolve("resources"))) {
                    throw new IllegalStateException("resource escapes ecosystem directory: " + path);
                }
                String resourceId = entry.path("resourceId").asText(resourceRoot + "/" + path);
                String resourceResponse = get(ecosystemUrl + "/api/project-resources/file?resourceId=" + encode(resourceId)
                        + (branchId == null || branchId.isBlank() ? "" : "&branchId=" + encode(branchId)));
                String content = json.readTree(resourceResponse).path("content").asText("");
                Files.createDirectories(target.getParent());
                Files.writeString(target, content);
                bytes += content.getBytes(StandardCharsets.UTF_8).length;
                downloaded++;
            }
            log.info("downloaded ecosystem {} ({}) from {}: {} resources, {}", name, projectId,
                    ecosystemUrl, downloaded, human(bytes));
            return new Downloaded(projectId, name, source, root.resolve("resources"), root);
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("cannot download ecosystem " + name + ": " + error.getMessage(), error);
        }
    }

    public void cleanup(Downloaded downloaded) {
        try {
            delete(downloaded.root());
            log.info("removed temporary ecosystem {}", downloaded.root());
        } catch (IOException error) {
            log.warn("cannot remove temporary ecosystem {}: {}", downloaded.root(), error.getMessage());
        }
    }

    private String get(String url) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(TIMEOUT).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException(url + " returned " + response.statusCode());
        }
        return response.body();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static void delete(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    public record Downloaded(String projectId, String name, String source, Path resources, Path root) {
    }
}
