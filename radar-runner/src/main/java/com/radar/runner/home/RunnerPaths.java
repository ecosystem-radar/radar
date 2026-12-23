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

import java.nio.file.Path;
import lombok.Getter;

/**
 * Single source of truth for every filesystem path used by the runner.
 *
 * <p>Every configurable path follows the same, deliberate resolution order:</p>
 * <ol>
 *   <li><b>Environment variable</b> — checked first; if the user set it, it wins.</li>
 *   <li><b>{@code ~/.radar/runner/config.yaml}</b> — used when the variable is not set.</li>
 *   <li><b>Runner-home default</b> — used when neither of the above is set.</li>
 * </ol>
 *
 * <p>Environment overrides and config keys:</p>
 * <table>
 *   <caption>Path settings</caption>
 *   <tr><th>Path</th><th>Environment override</th><th>config.yaml key</th></tr>
 *   <tr><td>cache</td><td>{@code RADAR_RUNNER_CACHE}</td><td>{@code cache}</td></tr>
 *   <tr><td>temporary files</td><td>{@code RADAR_RUNNER_TEMP}</td><td>{@code temp}</td></tr>
 *   <tr><td>generated grounds</td><td>{@code GROUND_DIRECTORY}</td><td>{@code grounds}</td></tr>
 *   <tr><td>temporary project repository</td><td>{@code RADAR_PROJECTS_DIRECTORY}</td><td>{@code projects}</td></tr>
 * </table>
 *
 * <p>The runner home itself ({@code ~/.radar/runner}) and its
 * {@code config.yaml} are fixed so that the config can always be found.</p>
 *
 * <p>Every launcher uses the same standard runner-home layout:</p>
 * <ul>
 *   <li>{@code ~/.radar/runner/cache} — extension/step cache;</li>
 *   <li>{@code ~/.radar/runner/tmp} — temporary workspace;</li>
 *   <li>{@code ~/.radar/runner/projects} — temporary project repository;</li>
 *   <li>{@code ~/.radar/runner/ground} — generated Compose grounds.</li>
 * </ul>
 *
 * <p>Any custom location can be selected explicitly through the matching
 * environment variable or {@code config.yaml} key.</p>
 */
@Getter
public class RunnerPaths {

    public static final String CONFIG_FILE = "config.yaml";
    public static final String CACHE_ENV = "RADAR_RUNNER_CACHE";
    public static final String TEMP_ENV = "RADAR_RUNNER_TEMP";
    public static final String GROUNDS_ENV = "GROUND_DIRECTORY";
    public static final String PROJECTS_ENV = "RADAR_PROJECTS_DIRECTORY";

    private final Path home;
    private final Path configFile;
    private final Path cacheDirectory;
    private final Path tempDirectory;
    private final Path groundDirectory;
    private final Path projectsDirectory;

    public RunnerPaths(Path home, Path configFile, Path cacheDirectory, Path tempDirectory, Path groundDirectory,
                       Path projectsDirectory) {
        this.home = normalize(home);
        this.configFile = normalize(configFile);
        this.cacheDirectory = normalize(cacheDirectory);
        this.tempDirectory = normalize(tempDirectory);
        this.groundDirectory = normalize(groundDirectory);
        this.projectsDirectory = normalize(projectsDirectory);
    }

    /** The fixed per-user runner home. */
    public static Path runtimeHome() {
        return Path.of(System.getProperty("user.home"), ".radar", "runner").toAbsolutePath().normalize();
    }

    /** Built-in runner-home defaults, without config.yaml or environment overrides. */
    public static RunnerPaths defaults(Path home) {
        Path normalizedHome = normalize(home);
        return new RunnerPaths(
                normalizedHome,
                normalizedHome.resolve(CONFIG_FILE),
                normalizedHome.resolve("cache"),
                normalizedHome.resolve("tmp"),
                defaultGroundDirectory(normalizedHome),
                normalizedHome.resolve("projects"));
    }

    /**
     * Resolves paths for one runner start.
     *
     * <p>Each path is resolved independently: environment variable first,
     * then {@code config.yaml}, then {@link #defaults(Path)}.</p>
     */
    public static RunnerPaths resolve(Path home, RunnerConfig config) {
        RunnerPaths defaults = defaults(home);
        return new RunnerPaths(
                defaults.getHome(),
                defaults.getConfigFile(),
                envOrConfig(CACHE_ENV, config == null ? null : config.getCacheDirectory(),
                        defaults.getCacheDirectory()),
                envOrConfig(TEMP_ENV, config == null ? null : config.getTempDirectory(),
                        defaults.getTempDirectory()),
                envOrConfig(GROUNDS_ENV, config == null ? null : config.getGroundDirectory(),
                        defaults.getGroundDirectory()),
                envOrConfig(PROJECTS_ENV, config == null ? null : config.getProjectsDirectory(),
                        defaults.getProjectsDirectory()));
    }

    private static Path envOrConfig(String envName, Path configValue, Path fallback) {
        // Step 1: the user's environment override.
        String override = System.getenv(envName);
        if (override != null && !override.isBlank()) {
            return normalize(Path.of(override.trim()));
        }
        // Step 2: the value from ~/.radar/runner/config.yaml.
        if (configValue != null) {
            return normalize(configValue);
        }
        // Step 3: the standard runner-home default.
        return fallback;
    }

    private static Path defaultGroundDirectory(Path home) {
        return home.resolve("ground");
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
