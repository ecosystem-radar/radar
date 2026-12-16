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

package com.ecosystems.radar.scansteps.repository;

import com.ecosystems.radar.RadarProperties;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

/** Reads GraphQL documents and variables from tests/resources. */
@Component
public class TestStepResourcesRepository {

    private final ObjectMapper mapper;
    private final Path defaultRoot;
    private final ThreadLocal<Path> currentRoot;

    public TestStepResourcesRepository(RadarProperties properties, ObjectMapper mapper) {
        this.mapper = mapper;
        this.defaultRoot = properties.getTestsDirectory().resolve("resources").toAbsolutePath().normalize();
        this.currentRoot = ThreadLocal.withInitial(() -> defaultRoot);
    }

    public void setTestsRoot(Path testsRoot) {
        currentRoot.set(testsRoot.resolve("resources").toAbsolutePath().normalize());
    }

    public void clearTestsRoot() {
        currentRoot.remove();
    }

    private Path root() {
        return currentRoot.get();
    }

    public String readFile(String relative) {
        Path file = resolve(relative);
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new TestFailureException("cannot read test resource " + relative + ": " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, String> readTree(String relative) {
        Path directory = resolveDirectory(relative);
        java.util.Map<String, String> files = new java.util.LinkedHashMap<>();
        try (java.util.stream.Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) {
                files.put(directory.relativize(path).toString().replace('\\', '/'),
                        Files.readString(path, StandardCharsets.UTF_8));
            }
        } catch (IOException error) {
            throw new TestFailureException("cannot read test resource directory " + relative + ": "
                    + error.getMessage());
        }
        return files;
    }

    private Path resolveDirectory(String resource) {
        String relative = resourcePath(resource);
        Path root = root();
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root) || path.equals(root) || !Files.isDirectory(path)) {
            throw new TestFailureException("test resource directory not found: " + relative);
        }
        return path;
    }

    public Map<String, Object> variables(String relative) {
        String text = readFile(relative);
        if (relative.endsWith(".json")) {
            try {
                return mapper.readValue(text, new TypeReference<>() {
                });
            } catch (IOException e) {
                throw new TestFailureException("cannot parse variables " + relative + ": " + e.getMessage());
            }
        }
        try {
            Object loaded = new Yaml().load(text);
            if (!(loaded instanceof Map<?, ?> map)) {
                throw new TestFailureException("variables file must contain a mapping: " + relative);
            }
            return (Map<String, Object>) map;
        } catch (YAMLException e) {
            throw new TestFailureException("cannot parse variables " + relative + ": " + e.getMessage());
        }
    }

    private static String resourcePath(String path) {
        String normalized = path.replace('\\', '/');
        if (!normalized.startsWith("/tests/resources/")) {
            throw new TestFailureException("resource path must start with /tests/resources/: " + path);
        }
        String relative = normalized.substring("/tests/resources/".length());
        if (relative.isBlank()) {
            throw new TestFailureException("test resource path is blank");
        }
        return relative;
    }

    private Path resolve(String resource) {
        String relative = resourcePath(resource);
        Path root = root();
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root) || path.equals(root)) {
            throw new TestFailureException("test resource escapes tests/resources: " + relative);
        }
        if (!Files.isRegularFile(path)) {
            throw new TestFailureException("test resource not found: " + relative);
        }
        return path;
    }
}
