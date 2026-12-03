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

package com.dockerconsole.config;

import java.nio.file.Path;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuration for the standalone Docker ground console. */
@Data
@ConfigurationProperties(prefix = "ground-console")
public class DockerConsoleProperties {
    /** Directory containing generated grounds, each with docker-compose.yml. */
    private Path groundDirectory = Path.of("/ground");
    /** Host path of the same directory, used by docker compose relative bindings. */
    private Path hostGroundDirectory;
    /** Test runner container joined to a ground network after start. */
    private String testRunnerContainer = "radar_tests";
}
