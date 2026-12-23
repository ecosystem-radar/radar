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

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.Getter;

/**
 * Single source of truth for every filesystem path used by the runner.
 *
 * <p>Every configurable path follows the same, deliberate resolution order:</p>
 * <ol>
 *   <li><b>Environment variable</b> — checked first; if the user set it, it wins.</li>
 *   <li><b>{@code ~/.radar/runner/config.yaml}</b> — used when the variable is not set.</li>
 *   <li><b>Installation default</b> — used when neither of the above is set.</li>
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
 * <p>Installation defaults when neither the environment variable nor the
 * config key is set:</p>
 * <table>
 *   <caption>Installation defaults</caption>
 *   <tr><th>Installation</th><th>cache / temp / projects</th><th>grounds</th></tr>
 *   <tr>
 *     <td>Local source ({@code ./start-runner.sh})</td>
 *     <td>{@code ~/.radar/runner/cache}, {@code tmp}, {@code projects}</td>
 *     <td>{@code <repository>/docker/ground}</td>
 *   </tr>
 *   <tr>
 *     <td>Installed macOS runner</td>
 *     <td>{@code ~/.radar/runner/cache}, {@code tmp}, {@code projects}</td>
 *     <td>{@code ~/.radar/runner/ground}</td>
 *   </tr>
 *   <tr>
 *     <td>Debian/RPM package</td>
 *     <td>{@code ~/.radar/runner/cache}, {@code tmp}, {@code projects}</td>
 *     <td>{@code /var/lib/radar-runner/ground}</td>
 *   </tr>
 * </table>
 *
 * <p>Source checkouts and packages are recognized by their standard layout:
 * a local source runner runs from class directories and finds
 * {@code settings.gradle.kts} and {@code radar-runner/} in the process working
 * directory or its parent ({@code bootRun} uses the {@code radar-runner}
 * module directory); the Debian/RPM package creates
 * {@code /var/lib/radar-runner/ground}. Every other installation, including
 * the installed macOS runner, uses the runner-home defaults.</p>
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

    /** Built-in installation defaults, without config.yaml or environment overrides. */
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
        // Step 3: the installation default.
        return fallback;
    }

    private static Path defaultGroundDirectory(Path home) {
        Path checkout = localCheckout();
        if (checkout != null) {
            return checkout.resolve("docker").resolve("ground");
        }
        Path packageDirectory = Path.of("/var/lib/radar-runner/ground");
        if (Files.isDirectory(packageDirectory)) {
            return packageDirectory;
        }
        return home.resolve("ground");
    }

    /**
     * Gradle {@code bootRun} runs from class directories; packaged runners run
     * from a jar. The resource protocol check avoids treating an installed jar
     * launched from a repository directory as a source runner. {@code bootRun}
     * uses the module directory, so the repository markers may be one level up.
     */
    private static Path localCheckout() {
        try {
            var resource = RunnerPaths.class.getResource("RunnerPaths.class");
            if (resource == null || !"file".equals(resource.getProtocol())) {
                return null;
            }
            Path candidate = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
            for (int level = 0; level < 3 && candidate != null; level++) {
                if (Files.isRegularFile(candidate.resolve("settings.gradle.kts"))
                        && Files.isDirectory(candidate.resolve("radar-runner"))) {
                    return candidate;
                }
                candidate = candidate.getParent();
            }
            return null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
