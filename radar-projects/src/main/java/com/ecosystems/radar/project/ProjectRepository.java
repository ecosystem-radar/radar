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

package com.ecosystems.radar.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Maps project ids and project-scoped entity ids to files under the configured projects root. */
public class ProjectRepository {

    private final Path root;

    public ProjectRepository(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public List<String> projectIds() {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        String branchId = ProjectBranchContext.get();
        try (Stream<Path> paths = Files.list(root)) {
            return paths.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(ProjectRepository::isProjectId)
                    .filter(projectId -> branchId == null || hasBranch(projectId, branchId))
                    .sorted()
                    .toList();
        } catch (IOException error) {
            throw new IllegalStateException("cannot list projects: " + error.getMessage(), error);
        }
    }

    /** Project directory containing all branch worktrees. */
    public Path projectDirectory(String projectId) {
        if (!isProjectId(projectId)) {
            throw new IllegalArgumentException("invalid project id: " + projectId);
        }
        Path project = root.resolve(projectId).normalize();
        if (!project.startsWith(root) || !Files.isDirectory(project)) {
            throw new IllegalArgumentException("project not found: " + projectId);
        }
        return project;
    }

    public Path projectRoot(String projectId) {
        return branchRoot(projectId, ProjectBranchContext.require());
    }

    public Path branchRoot(String projectId, String branchId) {
        String normalizedBranch = normalizedBranchId(branchId);
        Path project = projectDirectory(projectId);
        Path branch = project.resolve(normalizedBranch).normalize();
        if (!branch.startsWith(project) || !Files.isDirectory(branch)) {
            throw new IllegalArgumentException("branch not found: " + branchId);
        }
        return branch;
    }

    public boolean hasBranch(String projectId, String branchId) {
        try {
            Path branch = projectDirectory(projectId).resolve(normalizedBranchId(branchId)).normalize();
            return Files.isDirectory(branch);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    public String projectId(String entityId) {
        String normalized = normalizedEntityId(entityId);
        int slash = normalized.indexOf('/');
        return normalized.substring(0, slash);
    }

    public String relativePath(String entityId) {
        String normalized = normalizedEntityId(entityId);
        int slash = normalized.indexOf('/');
        String relative = normalized.substring(slash + 1);
        if (relative.isBlank()) {
            throw new IllegalArgumentException("entity path is blank: " + entityId);
        }
        return relative;
    }

    public Path file(String entityId) {
        return file(entityId, ProjectBranchContext.require());
    }

    public Path file(String entityId, String branchId) {
        String normalized = normalizedEntityId(entityId);
        int slash = normalized.indexOf('/');
        String projectId = normalized.substring(0, slash);
        String relative = normalized.substring(slash + 1);
        Path branch = branchRoot(projectId, branchId);
        Path file = branch.resolve(relative).normalize();
        if (!file.startsWith(branch)) {
            throw new IllegalArgumentException("entity path escapes branch folder: " + entityId);
        }
        return file;
    }

    private static String normalizedEntityId(String entityId) {
        String normalized = entityId.replace('\\', '/');
        if (!normalized.startsWith("/")) {
            throw new IllegalArgumentException("entity id must start with '/': " + entityId);
        }
        normalized = normalized.substring(1);
        int slash = normalized.indexOf('/');
        if (slash <= 0 || slash == normalized.length() - 1) {
            throw new IllegalArgumentException("project id and path are required in entity id: " + entityId);
        }
        return normalized;
    }

    private static String normalizedBranchId(String branchId) {
        if (branchId == null || branchId.isBlank()) {
            throw new IllegalArgumentException("branch id is required");
        }
        try {
            return UUID.fromString(branchId.trim()).toString();
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("invalid branch id: " + branchId, error);
        }
    }

    private static boolean isProjectId(String value) {
        try {
            return UUID.fromString(value).toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }
}
