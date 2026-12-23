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

import com.radar.runner.home.RunnerPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.yaml.snakeyaml.Yaml;

/**
 * Resolves the HTTP port before the Spring context starts listening.
 *
 * <p>Order: {@code RUNNER_PORT} environment variable first, then
 * {@code server.port} in {@code ~/.radar/runner/config.yaml}. The application
 * default in {@code application.yml} is used when neither is set.</p>
 */
public class RunnerPortEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Integer port = envPort();
        if (port == null) {
            port = configPort();
        }
        if (port != null) {
            environment.getPropertySources().addFirst(new MapPropertySource(
                    "runnerServerPort", Map.of("server.port", port)));
        }
    }

    private static Integer envPort() {
        String value = System.getenv("RUNNER_PORT");
        return parsePort(value);
    }

    private static Integer configPort() {
        Path configFile = RunnerPaths.runtimeHome().resolve(RunnerPaths.CONFIG_FILE);
        if (!Files.isRegularFile(configFile)) {
            return null;
        }
        try {
            Object loaded = new Yaml().load(Files.readString(configFile));
            if (!(loaded instanceof Map<?, ?> data)) {
                return null;
            }
            Object server = data.get("server");
            if (!(server instanceof Map<?, ?> serverData)) {
                return null;
            }
            Object port = serverData.get("port");
            return parsePort(port == null ? null : port.toString());
        } catch (IOException error) {
            return null;
        }
    }

    private static Integer parsePort(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            int port = Integer.parseInt(value.trim());
            return port > 0 ? port : null;
        } catch (NumberFormatException error) {
            return null;
        }
    }
}
