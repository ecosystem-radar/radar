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
import lombok.Data;

/** Persisted runner configuration from ~/.radar/runner/config.yaml. */
@Data
public class RunnerConfig {
    private String centralUrl;
    private String hubUrl;
    private String runnerId;
    private String runnerType;
    private String runnerName;
    private Path cacheDirectory;
    private Path tempDirectory;
    private Path groundDirectory;
    private Path projectsDirectory;
    private int serverPort;
}
