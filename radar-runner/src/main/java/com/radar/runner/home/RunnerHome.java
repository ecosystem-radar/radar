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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

/**
 * Creates and reads the standalone runner home.
 *
 * <p>The runner home is fixed at {@code ~/.radar/runner} for the user running
 * the process in every deployment mode ({@code /Users/<user>} on macOS and
 * {@code /home/<user>} or {@code /root} on Debian/RPM). The home always
 * contains {@code config.yaml}, the primary settings file.</p>
 *
 * <p>The other paths are resolved by {@link RunnerPaths}, which is the single
 * source of truth for the runner filesystem layout. By default the cache,
 * temporary workspace, temporary project repository and (for most
 * installations) generated grounds live under this home; the local source and
 * Debian/RPM package keep generated grounds in their installation-specific
 * directories instead. For each path the order is:</p>
 * <ol>
 *   <li>the environment variable ({@code RADAR_RUNNER_CACHE},
 *       {@code RADAR_RUNNER_TEMP}, {@code GROUND_DIRECTORY},
 *       {@code RADAR_PROJECTS_DIRECTORY});</li>
 *   <li>the matching key in {@code ~/.radar/runner/config.yaml}
 *       ({@code cache}, {@code temp}, {@code grounds}, {@code projects});</li>
 *   <li>the installation default.</li>
 * </ol>
 *
 * <p>Installation defaults (also documented in detail on
 * {@link RunnerPaths}):</p>
 * <ul>
 *   <li>local source checkout ({@code ./start-runner.sh}): grounds under
 *       {@code <repository>/docker/ground};</li>
 *   <li>installed macOS runner: grounds under {@code ~/.radar/runner/ground};</li>
 *   <li>Debian/RPM package: grounds under
 *       {@code /var/lib/radar-runner/ground} when that package directory
 *       exists.</li>
 * </ul>
 *
 * <p>The same environment-first rule applies to non-path settings read here:
 * {@code RADAR_CENTRAL_URL}, {@code RADAR_HUB_URL},
 * {@code RADAR_RUNNER_ID}, {@code RADAR_RUNNER_TYPE} and
 * {@code RADAR_RUNNER_NAME} override the corresponding {@code central},
 * {@code hub} and {@code runner} sections of {@code config.yaml}.</p>
 */
@Component
public class RunnerHome {

    private static final Logger log = LoggerFactory.getLogger(RunnerHome.class);

    private final String defaultCentralUrl;
    private final String defaultHubUrl;
    private final String defaultRunnerId;
    private final String defaultRunnerType;
    private final String defaultRunnerName;
    private final Path root;
    private volatile RunnerConfig config;
    private volatile RunnerPaths paths;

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
        this.root = RunnerPaths.runtimeHome();
    }

    public synchronized RunnerConfig initialize() {
        if (config != null) {
            return config;
        }
        Path configFile = root.resolve(RunnerPaths.CONFIG_FILE);
        try {
            Files.createDirectories(root);
            migrateLegacyConfig(configFile);
            if (!Files.exists(configFile)) {
                writeDefault(configFile);
            }
            RunnerConfig loaded = read(configFile);
            RunnerPaths resolved = RunnerPaths.resolve(root, loaded);
            Files.createDirectories(resolved.getTempDirectory().resolve("ecosystems"));
            Files.createDirectories(resolved.getCacheDirectory().resolve("units").resolve("docker"));
            Files.createDirectories(resolved.getCacheDirectory().resolve("steps"));
            Files.createDirectories(resolved.getGroundDirectory());
            Files.createDirectories(resolved.getProjectsDirectory());
            emptyCatalog(resolved.getCacheDirectory().resolve("units").resolve("catalog.json"), "units");
            emptyCatalog(resolved.getCacheDirectory().resolve("steps").resolve("catalog.json"), "steps");
            this.config = loaded;
            this.paths = resolved;
            log.info("runner home {}; config {}; central {}; hub {}; cache {}; temp {}; grounds {}; projects {}",
                    root, configFile, loaded.getCentralUrl(), loaded.getHubUrl(),
                    resolved.getCacheDirectory(), resolved.getTempDirectory(), resolved.getGroundDirectory(),
                    resolved.getProjectsDirectory());
            if (loaded.getRunnerId() == null || loaded.getRunnerId().isBlank()) {
                log.warn("runner is not configured: create it on the project CI/CD page and put its id in {}",
                        configFile);
            }
            return loaded;
        } catch (IOException error) {
            throw new IllegalStateException("cannot initialize runner home " + root, error);
        }
    }

    public RunnerPaths getPaths() {
        if (paths == null) {
            initialize();
        }
        return paths;
    }

    public RunnerConfig getConfig() {
        return config;
    }

    private void migrateLegacyConfig(Path configFile) throws IOException {
        Path legacy = Path.of(System.getProperty("user.home"), ".radar", "ranner", "config.yaml");
        if (!Files.exists(configFile) && Files.isRegularFile(legacy)) {
            Files.createDirectories(configFile.getParent());
            Files.copy(legacy, configFile);
            log.info("migrated runner config from {} to {}", legacy, configFile);
        }
    }

    private RunnerConfig read(Path configFile) throws IOException {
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
        RunnerConfig loaded = new RunnerConfig();
        // Step 1: environment variable. Step 2: config.yaml. Step 3: application default.
        loaded.setCentralUrl(env("RADAR_CENTRAL_URL", text(central.get("url"), defaultCentralUrl)));
        loaded.setHubUrl(env("RADAR_HUB_URL", text(hub.get("url"), defaultHubUrl)));
        loaded.setRunnerId(env("RADAR_RUNNER_ID", text(runner.get("id"), defaultRunnerId)));
        loaded.setRunnerType(env("RADAR_RUNNER_TYPE", text(runner.get("type"), defaultRunnerType)));
        loaded.setRunnerName(env("RADAR_RUNNER_NAME", text(runner.get("name"), defaultRunnerName)));
        loaded.setCacheDirectory(path(data.get("cache")));
        loaded.setTempDirectory(path(data.get("temp")));
        loaded.setGroundDirectory(path(data.get("grounds")));
        loaded.setProjectsDirectory(path(data.get("projects")));
        loaded.setServerPort(Integer.parseInt(env("RUNNER_PORT", text(server.get("port"), "8091"))));
        return loaded;
    }

    private void writeDefault(Path configFile) throws IOException {
        RunnerPaths defaults = RunnerPaths.defaults(root);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("central", Map.of("url", defaultCentralUrl));
        data.put("hub", Map.of("url", defaultHubUrl));
        Map<String, Object> runner = new LinkedHashMap<>();
        runner.put("id", defaultRunnerId);
        runner.put("type", defaultRunnerType);
        runner.put("name", defaultRunnerName);
        data.put("runner", runner);
        data.put("cache", defaults.getCacheDirectory().toString());
        data.put("temp", defaults.getTempDirectory().toString());
        data.put("grounds", defaults.getGroundDirectory().toString());
        data.put("projects", defaults.getProjectsDirectory().toString());
        data.put("server", Map.of("port", 8091));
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

    private static Path path(Object value) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        return Path.of(value.toString()).toAbsolutePath().normalize();
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
