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

package com.radar.runner.extensions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.runner.home.RunnerConfig;
import com.radar.runner.home.RunnerHome;
import com.radar.runner.home.RunnerPaths;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Mirrors radar-hub catalogs and jars into the runner's local cache. */
@Service
@RequiredArgsConstructor
public class HubCacheService {

    private static final Logger log = LoggerFactory.getLogger(HubCacheService.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private final RunnerHome home;
    private final RunnerPaths paths;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    public synchronized CacheResult sync() {
        RunnerConfig config = home.getConfig();
        if (config == null) config = home.initialize();
        Path root = paths.getCacheDirectory();
        try {
            int unitFiles = syncCatalog(config.getHubUrl(), "units", root.resolve("units"));
            extractUnitResources(root.resolve("units"));
            int stepFiles = syncCatalog(config.getHubUrl(), "steps", root.resolve("steps"));
            extractStepResources(root.resolve("steps"));
            int libraryFiles = syncCatalog(config.getHubUrl(), "libraries", root.resolve("libraries"));
            syncCatalog(config.getHubUrl(), "runtimes", root.resolve("runtimes"));
            syncCentralRuntimes(config, root.resolve("runtimes"));
            long bytes = size(root);
            CacheResult result = new CacheResult(unitFiles, stepFiles, libraryFiles, bytes);
            log.info("cache ready: {} unit jars, {} step jars, {} library jars, {} total",
                    unitFiles, stepFiles, libraryFiles, human(bytes));
            return result;
        } catch (IOException | InterruptedException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("cannot sync radar-hub cache: " + error.getMessage(), error);
        }
    }

    public CacheResult status() {
        Path root = paths.getCacheDirectory();
        return new CacheResult(countJars(root.resolve("units")), countJars(root.resolve("steps")),
                countJars(root.resolve("libraries")), size(root));
    }

    private void syncCentralRuntimes(RunnerConfig config, Path directory) throws IOException, InterruptedException {
        try {
            String remote = get(config.getCentralUrl() + "/api/runtimes");
            JsonNode entries = json.readTree(remote);
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("catalog.json"),
                    "{\n  \"runtimes\": " + json.writeValueAsString(entries) + "\n}\n");
        } catch (Exception error) {
            log.warn("cannot read runtimes from central; keeping hub catalog: {}", error.getMessage());
        }
    }

    private int syncCatalog(String hubUrl, String kind, Path directory) throws IOException, InterruptedException {
        Files.createDirectories(directory);
        Path catalogPath = directory.resolve("catalog.json");
        String remote = get(hubUrl + "/extensions/" + kind + "/catalog.json");
        JsonNode catalog = json.readTree(remote);
        List<JsonNode> entries = new ArrayList<>();
        catalog.path(kind).forEach(entries::add);
        int downloaded = 0;
        long bytes = 0;
        for (JsonNode entry : entries) {
            String file = entry.path("file").asText("");
            if (file.isBlank()) continue;
            String relative = "steps".equals(kind) && file.startsWith("steps/") ? file.substring("steps/".length()) : file;
            Path target = directory.resolve(relative).normalize();
            if (!target.startsWith(directory)) {
                throw new IllegalStateException("invalid extension path " + file);
            }
            String remoteUrl = hubUrl + "/extensions/" + kind + "/" + relative;
            String remoteHash = entry.path("hash").asText("");
            boolean current;
            if (!Files.exists(target)) {
                current = false;
            } else if (!remoteHash.isBlank()) {
                current = remoteHash.equals(sha256(target));
            } else {
                long remoteSize = remoteSize(remoteUrl);
                current = remoteSize < 0 || Files.size(target) == remoteSize;
            }
            if (current) continue;
            Files.createDirectories(target.getParent());
            byte[] content = getBytes(remoteUrl);
            Files.write(target, content);
            downloaded++;
            bytes += content.length;
            log.info("downloaded {} extension {} ({} / {})", kind, file, bytes, human(bytes));
        }
        Files.writeString(catalogPath, remote);
        log.info("{} catalog synced: {} entries, {} downloaded, {}", kind, entries.size(), downloaded, human(bytes));
        return countJars(directory);
    }

    private static String sha256(Path path) throws IOException {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private String get(String url) throws IOException, InterruptedException {
        return new String(getBytes(url), java.nio.charset.StandardCharsets.UTF_8);
    }

    private long remoteSize(String url) throws IOException, InterruptedException {
        HttpResponse<Void> response = http.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(TIMEOUT).method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() != 200) return -1;
        return response.headers().firstValueAsLong("content-length").orElse(-1);
    }

    private byte[] getBytes(String url) throws IOException, InterruptedException {
        HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException(url + " returned " + response.statusCode());
        }
        return response.body();
    }

    private void extractStepResources(Path steps) throws IOException {
        Path root = steps.toAbsolutePath().normalize();
        try (var jars = Files.walk(root)) {
            for (Path jar : jars.filter(path -> path.toString().endsWith(".jar")).toList()) {
                try (var archive = new java.util.jar.JarFile(jar.toFile())) {
                    archive.stream()
                            .filter(entry -> !entry.isDirectory()
                                    && entry.getName().startsWith("scansteps/"))
                            .forEach(entry -> {
                                Path target = root.resolve(entry.getName()).normalize();
                                if (!target.startsWith(root)) return;
                                try {
                                    Files.createDirectories(target.getParent());
                                    try (var input = archive.getInputStream(entry)) {
                                        Files.copy(input, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                                    }
                                } catch (IOException error) {
                                    throw new IllegalStateException("cannot extract " + entry.getName(), error);
                                }
                            });
                }
            }
        }
    }

    private void extractUnitResources(Path units) throws IOException {
        Path root = units.toAbsolutePath().normalize();
        try (var jars = Files.list(root.resolve("docker"))) {
            for (Path jar : jars.filter(path -> path.toString().endsWith(".jar")).toList()) {
                try (var archive = new java.util.jar.JarFile(jar.toFile())) {
                    archive.stream()
                            .filter(entry -> !entry.isDirectory()
                                    && entry.getName().startsWith("ecosystems/units/"))
                            .forEach(entry -> {
                                String relative = entry.getName().substring("ecosystems/units/".length());
                                Path target = root.resolve(relative).normalize();
                                if (!target.startsWith(root)) return;
                                try {
                                    Files.createDirectories(target.getParent());
                                    try (var input = archive.getInputStream(entry)) {
                                        Files.copy(input, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                                    }
                                } catch (IOException error) {
                                    throw new IllegalStateException("cannot extract " + entry.getName(), error);
                                }
                            });
                }
            }
        }
    }

    private int countJars(Path directory) {
        if (!Files.isDirectory(directory)) return 0;
        try (var paths = Files.walk(directory)) {
            return (int) paths.filter(path -> path.toString().endsWith(".jar")).count();
        } catch (IOException error) {
            return 0;
        }
    }

    private long size(Path directory) {
        if (!Files.isDirectory(directory)) return 0;
        try (var paths = Files.walk(directory)) {
            return paths.filter(Files::isRegularFile).mapToLong(path -> {
                try { return Files.size(path); } catch (IOException ignored) { return 0; }
            }).sum();
        } catch (IOException error) {
            return 0;
        }
    }

    public static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public record CacheResult(int unitJars, int stepJars, int libraryJars, long bytes) {
    }
}
