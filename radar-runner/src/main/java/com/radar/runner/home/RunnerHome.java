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

package com.radar.runner.home;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

/**
 * Creates and reads the standalone runner home.
 *
 * <p>The runner home is {@code ~/.radar/runner} for the user running the
 * process in every deployment mode ({@code /Users/<user>} on macOS and
 * {@code /home/<user>} or {@code /root} on Debian/RPM). Default layout:</p>
 * <ul>
 *   <li>{@code config.yaml} — central/hub URLs, runner identity, cache path and server port;</li>
 *   <li>{@code cache/} — downloaded extension artifacts and step resources, unless the
 *       {@code cache} setting in {@code config.yaml} points elsewhere;</li>
 *   <li>{@code tmp/} — temporary files and feature-test workspaces.</li>
 * </ul>
 *
 * <p>Generated Compose grounds are managed through {@code GROUND_DIRECTORY},
 * not by this class. Their location differs by launcher:</p>
 * <table>
 *   <caption>Generated ground locations</caption>
 *   <tr><th>Mode</th><th>Runner home</th><th>Ground directory</th></tr>
 *   <tr><td>Local source ({@code ./start-runner.sh})</td>
 *       <td>{@code ~/.radar/runner}</td><td>{@code <repository>/docker/ground}</td></tr>
 *   <tr><td>Installed macOS runner</td>
 *       <td>{@code ~/.radar/runner}</td><td>{@code ~/.radar/runner/ground}</td></tr>
 *   <tr><td>Debian/RPM package</td>
 *       <td>{@code ~/.radar/runner}</td>
 *       <td>{@code /var/lib/radar-runner/ground} when set in
 *           {@code /etc/radar-runner/radar-runner.env}; otherwise the
 *           {@code /ground} fallback</td></tr>
 * </table>
 *
 * <p>See {@link com.radar.runner.config.LocalRunnerProperties} for the
 * property and launcher details.</p>
 */
@Component
public class RunnerHome {

    private static final Logger log = LoggerFactory.getLogger(RunnerHome.class);

    private final String defaultCentralUrl;
    private final String defaultHubUrl;
    private final String defaultRunnerId;
    private final String defaultRunnerType;
    private final String defaultRunnerName;
    @Getter
    private final Path root;
    @Getter
    private final Path configFile;
    private final Path defaultCacheDirectory;
    @Getter
    private final Path tempDirectory;
    @Getter
    private RunnerConfig config;

    public RunnerHome(@Value("${radar.runner.central-url:http://localhost:8090}") String centralUrl,
                      @Value("${radar.runner.hub-url:http://localhost:8098}") String hubUrl,
                      @Value("${radar.runner.id:}") String runnerId,
                      @Value("${radar.runner.type:docker-mac}") String runnerType,
                      @Value("${radar.runner.name:local-runner}") String runnerName) {
        this.defaultCentralUrl = centralUrl;
        this.defaultHubUrl = hubUrl;
        this.defaultRunnerId = runnerId;
        this.defaultRunnerType = runnerType;
        this.defaultRunnerName = runnerName;
        this.root = Path.of(System.getProperty("user.home"), ".radar", "runner");
        this.configFile = root.resolve("config.yaml");
        this.defaultCacheDirectory = root.resolve("cache");
        this.tempDirectory = root.resolve("tmp");
    }

    public synchronized RunnerConfig initialize() {
        try {
            Files.createDirectories(tempDirectory.resolve("ecosystems"));
            Files.createDirectories(root);
            migrateLegacyConfig();
            if (!Files.exists(configFile)) {
                writeDefault();
            }
            this.config = read();
            Path cache = config.getCacheDirectory();
            Files.createDirectories(cache.resolve("units").resolve("docker"));
            Files.createDirectories(cache.resolve("steps"));
            emptyCatalog(cache.resolve("units").resolve("catalog.json"), "units");
            emptyCatalog(cache.resolve("steps").resolve("catalog.json"), "steps");
            log.info("runner home {}; central {}; hub {}; cache {}",
                    root, config.getCentralUrl(), config.getHubUrl(), config.getCacheDirectory());
            if (config.getRunnerId() == null || config.getRunnerId().isBlank()) {
                log.warn("runner is not configured: create it on the project CI/CD page and put its id in {}",
                        configFile);
            }
            return config;
        } catch (IOException error) {
            throw new IllegalStateException("cannot initialize runner home " + root, error);
        }
    }

    public Path getCacheDirectory() {
        return config != null && config.getCacheDirectory() != null
                ? config.getCacheDirectory() : defaultCacheDirectory;
    }

    private void migrateLegacyConfig() throws IOException {
        Path legacy = Path.of(System.getProperty("user.home"), ".radar", "ranner", "config.yaml");
        if (!Files.exists(configFile) && Files.isRegularFile(legacy)) {
            Files.copy(legacy, configFile);
            log.info("migrated runner config from {} to {}", legacy, configFile);
        }
    }

    private RunnerConfig read() throws IOException {
        Map<String, Object> data = new Yaml().load(Files.readString(configFile));
        if (data == null) data = Map.of();
        @SuppressWarnings("unchecked")
        Map<String, Object> central = (Map<String, Object>) data.getOrDefault("central", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> hub = (Map<String, Object>) data.getOrDefault("hub", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> runner = (Map<String, Object>) data.getOrDefault("runner", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> server = (Map<String, Object>) data.getOrDefault("server", Map.of());
        RunnerConfig config = new RunnerConfig();
        config.setCentralUrl(text(central.get("url"), defaultCentralUrl));
        config.setHubUrl(text(hub.get("url"), defaultHubUrl));
        config.setRunnerId(env("RADAR_RUNNER_ID", text(runner.get("id"), defaultRunnerId)));
        config.setRunnerType(env("RADAR_RUNNER_TYPE", text(runner.get("type"), defaultRunnerType)));
        config.setRunnerName(env("RADAR_RUNNER_NAME", text(runner.get("name"), defaultRunnerName)));
        String cache = text(data.get("cache"), defaultCacheDirectory.toString());
        config.setCacheDirectory(Path.of(cache).toAbsolutePath().normalize());
        config.setServerPort(Integer.parseInt(text(server.get("port"), "8091")));
        return config;
    }

    private void writeDefault() throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("central", Map.of("url", defaultCentralUrl));
        data.put("hub", Map.of("url", defaultHubUrl));
        Map<String, Object> runner = new LinkedHashMap<>();
        runner.put("id", defaultRunnerId);
        runner.put("type", defaultRunnerType);
        runner.put("name", defaultRunnerName);
        data.put("runner", runner);
        data.put("cache", defaultCacheDirectory.toString());
        data.put("server", Map.of("port", 8091));
        Files.createDirectories(root);
        Files.writeString(configFile, new Yaml().dump(data));
        log.info("created runner configuration {}", configFile);
    }

    private void emptyCatalog(Path path, String key) throws IOException {
        if (!Files.exists(path)) {
            Files.writeString(path, "{\n  \"" + key + "\": []\n}\n");
        }
    }

    private static String text(Object value, String fallback) {
        return value == null || value.toString().isBlank() ? fallback : value.toString();
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
