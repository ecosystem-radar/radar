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

import lombok.NonNull;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Maps project ids and project-scoped entity ids to files under the configured projects root.
 *
 * <p>Radar-owned files (ecosystems, tests and their resources) always live in a
 * fixed {@code radar/} folder inside a branch worktree. Public entity ids and
 * UI paths never contain that folder; only this repository's path resolution
 * sees it. The rest of the branch is free for application source code.</p>
 */
public class ProjectRepository {

    private static final String RADAR_DIRECTORY = "radar";

    private final Path root;

    public ProjectRepository(@NonNull Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public List<String> projectIds(@NonNull String branchId) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.list(root)) {
            return paths.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(ProjectRepository::isProjectId)
                    .filter(projectId -> hasBranch(projectId, branchId))
                    .sorted()
                    .toList();
        } catch (IOException error) {
            throw new IllegalStateException("cannot list projects: " + error.getMessage(), error);
        }
    }

    /** Project directory containing all branch worktrees. */
    public Path projectDirectory(@NonNull String projectId) {
        if (!isProjectId(projectId)) {
            throw new IllegalArgumentException("invalid project id: " + projectId);
        }
        Path project = root.resolve(projectId).normalize();
        if (!project.startsWith(root) || !Files.isDirectory(project)) {
            throw new IllegalArgumentException("project not found: " + projectId);
        }
        return project;
    }

    /**
     * Radar-owned content root inside a branch. Public paths such as
     * {@code /tests/features/...} are resolved below this folder, while the
     * branch root outside it stays available for normal application source.
     */
    public Path projectRoot(@NonNull String projectId, @NonNull String branchId) {
        return radarRoot(branchRoot(projectId, branchId));
    }

    /** Returns the hidden {@code radar/} folder for an already resolved branch root. */
    public static Path radarRoot(@NonNull Path branchRoot) {
        return branchRoot.resolve(RADAR_DIRECTORY).normalize();
    }

    /** Creates an empty branch directory under this repository root. */
    public Path createBranchRoot(@NonNull String projectId, @NonNull String branchId) {
        if (!isProjectId(projectId)) {
            throw new IllegalArgumentException("invalid project id: " + projectId);
        }
        Path branch = root.resolve(projectId).resolve(normalizedBranchId(branchId)).normalize();
        if (!branch.startsWith(root)) {
            throw new IllegalArgumentException("invalid branch id: " + branchId);
        }
        try {
            Files.createDirectories(branch);
        } catch (IOException error) {
            throw new IllegalStateException("cannot create branch directory " + branch + ": " + error.getMessage(), error);
        }
        return branch;
    }

    public Path branchRoot(@NonNull String projectId, @NonNull String branchId) {
        String normalizedBranch = normalizedBranchId(branchId);
        Path project = projectDirectory(projectId);
        Path branch = project.resolve(normalizedBranch).normalize();
        if (!branch.startsWith(project) || !Files.isDirectory(branch)) {
            throw new IllegalArgumentException("branch not found: " + branchId);
        }
        return branch;
    }

    public boolean hasBranch(@NonNull String projectId, @NonNull String branchId) {
        try {
            Path branch = projectDirectory(projectId).resolve(normalizedBranchId(branchId)).normalize();
            return Files.isDirectory(branch);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    public String projectId(@NonNull String entityId) {
        String normalized = normalizedEntityId(entityId);
        int slash = normalized.indexOf('/');
        return normalized.substring(0, slash);
    }

    public String relativePath(@NonNull String entityId) {
        String normalized = normalizedEntityId(entityId);
        int slash = normalized.indexOf('/');
        String relative = normalized.substring(slash + 1);
        if (relative.isBlank()) {
            throw new IllegalArgumentException("entity path is blank: " + entityId);
        }
        return relative;
    }

    /** Returns the entity file name from a public id. */
    public String fileName(@NonNull String entityId) {
        return Path.of(relativePath(entityId)).getFileName().toString();
    }

    /** Returns the entity name from a public id, without the file extension. */
    public String name(@NonNull String entityId) {
        return name(Path.of(fileName(entityId)));
    }

    /** Returns a file name without its last extension. */
    public String name(@NonNull Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    public Path file(@NonNull String entityId, @NonNull String branchId) {
        String normalized = normalizedEntityId(entityId);
        int slash = normalized.indexOf('/');
        String projectId = normalized.substring(0, slash);
        String relative = normalized.substring(slash + 1);
        Path root = projectRoot(projectId, branchId);
        Path file = root.resolve(relative).normalize();
        if (!file.startsWith(root)) {
            throw new IllegalArgumentException("entity path escapes radar folder: " + entityId);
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
