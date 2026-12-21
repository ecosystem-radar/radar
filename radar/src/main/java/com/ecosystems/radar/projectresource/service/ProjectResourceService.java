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

package com.ecosystems.radar.projectresource.service;

import lombok.NonNull;
import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.radar.projectresource.model.ProjectResource;
import com.ecosystems.radar.projectresource.model.ProjectResourceFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Reads and edits project resources under tests/resources and ecosystems/resources. */
@Service
@RequiredArgsConstructor
public class ProjectResourceService {

    /** Resources above this size are not shown in the browser editor. */
    public static final long MAX_EDITABLE_BYTES = 1024L * 1024L;

    private static final Set<String> IMAGE = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "tif", "tiff", "avif", "heic");
    private static final Set<String> AUDIO = Set.of(
            "mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "wma");
    private static final Set<String> BINARY = Set.of(
            "pdf", "zip", "gz", "tgz", "tar", "7z", "rar", "jar", "class", "bin", "exe", "dll",
            "so", "dylib", "woff", "woff2", "ttf", "otf", "eot", "doc", "docx", "xls", "xlsx",
            "ppt", "pptx", "mp4", "mov", "avi", "webm");

    private static final String README = "README.md";
    private static final String TEST_ROOT = "tests/resources";
    private static final String ECOSYSTEM_ROOT = "ecosystems/resources";
    private static final String DEFINITIONS_ROOT = "ecosystems/definitions";
    private static final String FEATURES_ROOT = "tests/features";
    private static final String PLANS_ROOT = "tests/plans";

    private final ProjectRepository projects;

    public List<ProjectResource> list(@NonNull String resourceId, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        String rootName = root(resourceId);
        String relative = relative(resourceId, rootName);
        if (!relative.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "resourceId must be a resource root: " + resourceId);
        }
        Path root = root(projectId, branchId, rootName);
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(root)) {
            List<ProjectResource> entries = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(path -> root.relativize(path).toString()))
                    .forEach(path -> {
                        ProjectResource item = entry(root, path);
                        item.setResourceId(resourceId(projectId, rootName, item.getPath()));
                        entries.add(item);
                    });
            return entries;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot list resources: " + error.getMessage());
        }
    }

    public List<String> listFolders(@NonNull String resourceId, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        String rootName = folderRoot(resourceId);
        String relative = relative(resourceId, rootName);
        Path root = root(projectId, branchId, rootName);
        Path directory = relative.isEmpty() ? root : resolve(root, relative);
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(Files::isDirectory)
                    .filter(path -> !path.equals(directory))
                    .map(path -> root.relativize(path).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot list project folders: " + error.getMessage());
        }
    }

    public void renameFolder(@NonNull String folderId, @NonNull String name, @NonNull String branchId) {
        String normalizedName = name.trim();
        if (normalizedName.isBlank() || normalizedName.equals(".") || normalizedName.equals("..")
                || !normalizedName.matches("[A-Za-z0-9._-]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid folder name: " + name);
        }
        String projectId = projects.projectId(folderId);
        String rootName = folderRoot(folderId);
        String relative = relative(folderId, rootName);
        if (relative.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Required folders cannot be renamed");
        }
        Path root = root(projectId, branchId, rootName);
        Path source = resolve(root, relative);
        if (!Files.isDirectory(source)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "folder not found: " + relative);
        }
        Path target = source.resolveSibling(normalizedName).normalize();
        if (!target.startsWith(root) || target.equals(source)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid folder name: " + name);
        }
        if (Files.exists(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "folder already exists: " + target.getFileName());
        }
        try {
            Files.move(source, target);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot rename folder: " + error.getMessage());
        }
    }

    public ProjectResourceFile read(@NonNull String resourceId, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        if (isReadme(resourceId)) {
            Path root = projects.projectRoot(projectId, branchId);
            Path file = root.resolve(README).normalize();
            if (!Files.isRegularFile(file)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "resource not found: " + resourceId);
            }
            ProjectResource entry = entry(root, file);
            String content = null;
            if (entry.isEditable()) {
                try {
                    content = Files.readString(file, StandardCharsets.UTF_8);
                } catch (IOException error) {
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "cannot read resource: " + error.getMessage());
                }
            }
            ProjectResourceFile result = new ProjectResourceFile();
            result.setPath(entry.getPath());
            result.setResourceId(resourceId);
            result.setSize(entry.getSize());
            result.setKind(entry.getKind());
            result.setEditable(entry.isEditable());
            result.setContent(content);
            return result;
        }
        String rootName = root(resourceId);
        String relative = relative(resourceId, rootName);
        Path root = root(projectId, branchId, rootName);
        Path file = resolve(root, relative);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "resource not found: " + resourceId);
        }
        ProjectResource entry = entry(root, file);
        String content = null;
        if (entry.isEditable()) {
            try {
                content = Files.readString(file, StandardCharsets.UTF_8);
            } catch (IOException error) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "cannot read resource: " + error.getMessage());
            }
        }
        ProjectResourceFile result = new ProjectResourceFile();
        result.setPath(entry.getPath());
        result.setResourceId(resourceId(projectId, rootName, entry.getPath()));
        result.setSize(entry.getSize());
        result.setKind(entry.getKind());
        result.setEditable(entry.isEditable());
        result.setContent(content);
        return result;
    }

    public void createFolder(@NonNull String resourceId, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        String rootName = folderRoot(resourceId);
        String relative = relative(resourceId, rootName);
        Path root = root(projectId, branchId, rootName);
        Path directory = resolve(root, relative);
        if (Files.exists(directory)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "folder already exists: " + relative);
        }
        try {
            Files.createDirectories(directory);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot create folder: " + error.getMessage());
        }
    }

    public void deleteFolder(@NonNull String resourceId, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        String rootName = folderRoot(resourceId);
        String relative = relative(resourceId, rootName);
        Path root = root(projectId, branchId, rootName);
        Path directory = resolve(root, relative);
        if (!Files.isDirectory(directory)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "folder not found: " + relative);
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException error) {
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "cannot delete folder: " + error.getMessage());
                }
            });
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot delete folder: " + error.getMessage());
        }
    }

    public ProjectResourceFile createFile(@NonNull String resourceId, @NonNull String content, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        if (isReadme(resourceId)) {
            Path root = projects.projectRoot(projectId, branchId);
            Path file = root.resolve(README).normalize();
            if (Files.exists(file)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "resource already exists: " + README);
            }
            try {
                Files.createDirectories(root);
                Files.writeString(file, content, StandardCharsets.UTF_8);
            } catch (IOException error) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "cannot create resource: " + error.getMessage());
            }
            return read(resourceId, branchId);
        }
        String rootName = root(resourceId);
        String relative = relative(resourceId, rootName);
        Path root = root(projectId, branchId, rootName);
        Path file = resolve(root, relative);
        if (Files.exists(file)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "resource already exists: " + relative);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot create resource: " + error.getMessage());
        }
        return read(resourceId(projectId, rootName, relative), branchId);
    }

    public ProjectResourceFile save(@NonNull String resourceId, @NonNull String content, @NonNull String branchId) {
        String projectId = projects.projectId(resourceId);
        if (isReadme(resourceId)) {
            Path root = projects.projectRoot(projectId, branchId);
            Path file = root.resolve(README).normalize();
            if (Files.isDirectory(file)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "resource is a folder: " + README);
            }
            if (Files.isRegularFile(file) && !entry(root, file).isEditable()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "file is too large or is not a text file: " + README);
            }
            try {
                Files.createDirectories(root);
                Files.writeString(file, content, StandardCharsets.UTF_8);
            } catch (IOException error) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "cannot save resource: " + error.getMessage());
            }
            return read(resourceId, branchId);
        }
        String rootName = root(resourceId);
        String relative = relative(resourceId, rootName);
        Path root = root(projectId, branchId, rootName);
        Path file = resolve(root, relative);
        if (Files.isDirectory(file)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "resource is a folder: " + relative);
        }
        if (Files.isRegularFile(file) && !entry(root, file).isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "file is too large or is not a text file: " + relative);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot save resource: " + error.getMessage());
        }
        return read(resourceId(projectId, rootName, relative), branchId);
    }

    private boolean isReadme(String resourceId) {
        try {
            return projects.relativePath(resourceId).equals(README);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private String root(String resourceId) {
        String relative;
        try {
            relative = projects.relativePath(resourceId);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage());
        }
        if (relative.equals(TEST_ROOT) || relative.startsWith(TEST_ROOT + "/")) return TEST_ROOT;
        if (relative.equals(ECOSYSTEM_ROOT) || relative.startsWith(ECOSYSTEM_ROOT + "/")) return ECOSYSTEM_ROOT;
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "resourceId must point under /tests/resources/ or /ecosystems/resources/: " + resourceId);
    }

    private String folderRoot(String folderId) {
        String relative;
        try {
            relative = projects.relativePath(folderId);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage());
        }
        for (String root : List.of(DEFINITIONS_ROOT, FEATURES_ROOT, PLANS_ROOT, TEST_ROOT, ECOSYSTEM_ROOT)) {
            if (relative.equals(root) || relative.startsWith(root + "/")) return root;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "folderId must point under a project tree root: " + folderId);
    }

    private String relative(String resourceId, String rootName) {
        String relative = projects.relativePath(resourceId);
        if (relative.equals(rootName)) return "";
        return relative.substring(rootName.length() + 1);
    }

    private Path root(String projectId, String branchId, String rootName) {
        return projects.projectRoot(projectId, branchId).resolve(rootName).normalize();
    }

    private static String resourceId(String projectId, String rootName, String path) {
        return "/" + projectId + "/" + rootName + "/" + path;
    }

    private Path resolve(Path root, String relative) {
        if (relative.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "resource path is blank");
        }
        Path file = root.resolve(relative).normalize();
        if (!file.startsWith(root) || file.equals(root)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid resource path: " + relative);
        }
        return file;
    }

    private ProjectResource entry(Path root, Path file) {
        String path = root.relativize(file).toString().replace('\\', '/');
        long size;
        try {
            size = Files.size(file);
        } catch (IOException error) {
            size = 0;
        }
        String kind = kind(file);
        ProjectResource entry = new ProjectResource();
        entry.setPath(path);
        entry.setSize(size);
        entry.setKind(kind);
        entry.setEditable("text".equals(kind) && size <= MAX_EDITABLE_BYTES);
        return entry;
    }

    private String kind(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : "";
        if (IMAGE.contains(extension)) {
            return "image";
        }
        if (AUDIO.contains(extension)) {
            return "audio";
        }
        if (BINARY.contains(extension)) {
            return "binary";
        }
        return looksBinary(file) ? "binary" : "text";
    }

    private boolean looksBinary(Path file) {
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read = input.read(buffer);
            for (int i = 0; i < read; i++) {
                if (buffer[i] == 0) {
                    return true;
                }
            }
        } catch (IOException ignored) {
            return true;
        }
        return false;
    }
}
