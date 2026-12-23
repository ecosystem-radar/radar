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

package com.radar.runner.config;

import java.nio.file.Path;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the standalone Docker ground console.
 *
 * <p>Generated grounds are disposable Compose projects, one directory per
 * ecosystem and branch. They are stored under {@link #groundDirectory}.</p>
 */
@Data
@ConfigurationProperties(prefix = "local-runner")
public class LocalRunnerProperties {
    /**
     * Directory containing generated grounds, each with a docker-compose.yml.
     *
     * <p>Actual location by launcher:</p>
     * <ul>
     *   <li>{@code ./start-runner.sh} in a source checkout: {@code <repository>/docker/ground};</li>
     *   <li>installed macOS runner: {@code ~/.radar/runner/ground};</li>
     *   <li>Debian/RPM package: {@code /var/lib/radar-runner/ground} when set in
     *       {@code /etc/radar-runner/radar-runner.env};</li>
     *   <li>when {@code GROUND_DIRECTORY} is not set: {@code /ground} (legacy fallback).</li>
     * </ul>
     */
    private Path groundDirectory = Path.of("/ground");
}
