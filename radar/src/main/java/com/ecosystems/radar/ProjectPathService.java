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

    private final RadarProperties properties;
    private final ProjectDirectoryResolver resolver;

    public List<String> projectIds() {
        return resolver.projectIds();
    }

    public Path projectsRoot() {
        return properties.getProjectsDirectory().toAbsolutePath().normalize();
    }

    public Path projectRoot(String projectId) {
        return resolver.projectRoot(projectId)
                .orElseThrow(() -> new TestFailureException("project not found: " + projectId));
    }

    public String projectId(String entityId) {
        String normalized = entityId.replace('\\', '/');
        int slash = normalized.indexOf('/');
        if (slash <= 0) {
            throw new TestFailureException("project id is required in path: " + entityId);
        }
        String projectId = normalized.substring(0, slash);
        projectRoot(projectId);
        return projectId;
    }

    public Path workspaceRoot(String workspaceId) {
        String normalized = workspaceId.replace('\\', '/');
        int slash = normalized.indexOf('/');
        if (slash < 0) return projectRoot(normalized);
        return workspaceRoot(normalized.substring(0, slash), normalized.substring(slash + 1));
    }

    public Path testsRoot(String workspaceId) {
        return workspaceRoot(workspaceId).resolve("tests").normalize();
    }

    public Path testsRoot(ResolvedPath resolved) {
        return workspaceRoot(resolved).resolve("tests").normalize();
    }

    public Path workspaceRoot(ResolvedPath resolved) {
        return projectRoot(resolved.getProjectId()).resolve(resolved.getWorkspace()).normalize();
    }

    public Path workspaceRoot(String projectId, String workspace) {
        return projectRoot(projectId).resolve(workspace).normalize();
    }

    public ResolvedPath resolve(String path) {
        String normalized = path.replace('\\', '/');
        int slash = normalized.indexOf('/');
        if (slash <= 0) {
            throw new TestFailureException("project id is required in path: " + path);
        }
        String project = normalized.substring(0, slash);
        projectRoot(project);
        normalized = normalized.substring(slash + 1);
        String workspace = "";
        if (normalized.startsWith(".drafts/")) {
            int workspaceEnd = normalized.indexOf('/', ".drafts/".length());
            if (workspaceEnd < 0) {
                throw new TestFailureException("invalid draft path");
            }
            workspace = normalized.substring(0, workspaceEnd);
            normalized = normalized.substring(workspaceEnd + 1);
            Path root = projectRoot(project).resolve(workspace).normalize();
            if (!Files.isDirectory(root)) {
                throw new TestFailureException("draft not found: " + workspace);
            }
        }
        if (normalized.isBlank()) {
            throw new TestFailureException("path is blank");
        }
        return new ResolvedPath(project, workspace, normalized);
    }

    public String prefix(String projectId, String relative) {
        return projectId + "/" + relative;
    }

    public List<ResolvedPath> all(String folder, String suffix) {
        List<ResolvedPath> result = new ArrayList<>();
        for (String project : projectIds()) {
            Path projectRoot = projectRoot(project);
            List<Path> workspaces = new ArrayList<>();
            workspaces.add(projectRoot);
            Path drafts = projectRoot.resolve(".drafts").normalize();
            if (Files.isDirectory(drafts)) {
                try (Stream<Path> paths = Files.list(drafts)) {
                    paths.filter(Files::isDirectory).sorted().forEach(workspaces::add);
                } catch (IOException e) {
                    throw new TestFailureException("cannot list drafts: " + e.getMessage());
                }
            }
            for (Path workspaceRoot : workspaces) {
                String workspace = workspaceRoot.equals(projectRoot) ? ""
                        : projectRoot.relativize(workspaceRoot).toString().replace('\\', '/');
                Path root = workspaceRoot.resolve("tests").resolve(folder).normalize();
                if (!Files.isDirectory(root)) continue;
                try (Stream<Path> paths = Files.walk(root)) {
                    paths.filter(Files::isRegularFile)
                            .filter(path -> path.getFileName().toString().endsWith(suffix))
                            .sorted()
                            .forEach(path -> result.add(new ResolvedPath(project, workspace,
                                    root.relativize(path).toString().replace('\\', '/'))));
                } catch (IOException e) {
                    throw new TestFailureException("cannot list " + folder + ": " + e.getMessage());
                }
            }
        }
        return result;
    }

    @Data
    @AllArgsConstructor
    public static class ResolvedPath {
        private String projectId;
        private String workspace;
        private String relativePath;

        public String path() {
            return Path.of(projectId, workspace, relativePath).toString().replace('\\', '/');
        }

        public String prefix() {
            return Path.of(projectId, workspace).toString().replace('\\', '/') + "/";
        }
    }
}
