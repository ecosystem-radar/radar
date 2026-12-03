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

package com.ecosystems.radar;

import com.ecosystems.radar.feature.exception.TestFailureException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Resolves project-scoped feature/plan paths under the projects directory. */
@Component
@RequiredArgsConstructor
public class ProjectPathService {

    private static final String DEFAULT_PROJECT = "radar-project";
    private final RadarProperties properties;

    public List<String> projectIds() {
        Path root = projectsRoot();
        if (!Files.isDirectory(root)) {
            return List.of(DEFAULT_PROJECT);
        }
        try (Stream<Path> paths = Files.list(root)) {
            List<String> ids = paths.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .sorted()
                    .toList();
            return ids.isEmpty() ? List.of(DEFAULT_PROJECT) : ids;
        } catch (IOException e) {
            throw new TestFailureException("cannot list projects: " + e.getMessage());
        }
    }

    public Path projectsRoot() {
        if (properties.getProjectsDirectory() != null) {
            return properties.getProjectsDirectory().toAbsolutePath().normalize();
        }
        Path tests = properties.getTestsDirectory();
        if (tests == null) {
            throw new TestFailureException("projects directory is not configured");
        }
        return tests.toAbsolutePath().normalize().getParent();
    }

    public Path testsRoot(String projectId) {
        return projectsRoot().resolve(projectId).resolve("tests").normalize();
    }

    public ResolvedPath resolve(String path, String defaultProject) {
        String normalized = path == null ? "" : path.replace('\\', '/');
        String project = defaultProject == null || defaultProject.isBlank() ? DEFAULT_PROJECT : defaultProject;
        List<String> projects = projectIds();
        int slash = normalized.indexOf('/');
        if (slash > 0) {
            String candidate = normalized.substring(0, slash);
            if (projects.contains(candidate)) {
                project = candidate;
                normalized = normalized.substring(slash + 1);
            }
        }
        if (normalized.isBlank()) {
            throw new TestFailureException("path is blank");
        }
        return new ResolvedPath(project, normalized);
    }

    public String prefix(String projectId, String relative) {
        return projectId + "/" + relative;
    }

    public List<ResolvedPath> all(String folder, String suffix) {
        List<ResolvedPath> result = new ArrayList<>();
        for (String project : projectIds()) {
            Path root = testsRoot(project).resolve(folder).normalize();
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(suffix))
                        .sorted()
                        .forEach(path -> result.add(new ResolvedPath(project,
                                root.relativize(path).toString().replace('\\', '/'))));
            } catch (IOException e) {
                throw new TestFailureException("cannot list " + folder + ": " + e.getMessage());
            }
        }
        return result;
    }

    @Data
    @AllArgsConstructor
    public static class ResolvedPath {
        private String projectId;
        private String relativePath;

        public String path() {
            return projectId + "/" + relativePath;
        }
    }
}
