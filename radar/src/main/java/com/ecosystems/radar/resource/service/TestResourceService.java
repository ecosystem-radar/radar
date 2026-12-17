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

package com.ecosystems.radar.resource.service;

import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.radar.resource.model.ResourceEntry;
import com.ecosystems.radar.resource.model.ResourceFile;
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

/** Reads and edits the test resources of a project. */
@Service
@RequiredArgsConstructor
public class TestResourceService {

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

    private static final String ROOT = "tests/resources";

    private final ProjectRepository projects;

    public List<ResourceEntry> list(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String relative = relative(resourceId);
        if (!relative.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "resourceId must be a resource root: " + resourceId);
        }
        Path root = resourcesRoot(projectId, branchId);
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(root)) {
            List<ResourceEntry> entries = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(path -> root.relativize(path).toString()))
                    .forEach(path -> {
                        ResourceEntry item = entry(root, path);
                        item.setResourceId(resourceId(projectId, item.getPath()));
                        entries.add(item);
                    });
            return entries;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot list resources: " + error.getMessage());
        }
    }

    public ResourceFile read(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String relative = relative(resourceId);
        Path root = resourcesRoot(projectId, branchId);
        Path file = resolve(root, relative);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "resource not found: " + resourceId);
        }
        ResourceEntry entry = entry(root, file);
        String content = null;
        if (entry.isEditable()) {
            try {
                content = Files.readString(file, StandardCharsets.UTF_8);
            } catch (IOException error) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "cannot read resource: " + error.getMessage());
            }
        }
        ResourceFile result = new ResourceFile();
        result.setPath(entry.getPath());
        result.setResourceId(resourceId(projectId, entry.getPath()));
        result.setSize(entry.getSize());
        result.setKind(entry.getKind());
        result.setEditable(entry.isEditable());
        result.setContent(content);
        return result;
    }

    public void createFolder(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String relative = relative(resourceId);
        Path root = resourcesRoot(projectId, branchId);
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

    public void deleteFolder(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String relative = relative(resourceId);
        Path root = resourcesRoot(projectId, branchId);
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

    public ResourceFile save(String resourceId, String content, String branchId) {
        String projectId = projects.projectId(resourceId);
        String relative = relative(resourceId);
        Path root = resourcesRoot(projectId, branchId);
        Path file = resolve(root, relative);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "resource not found: " + relative);
        }
        ResourceEntry entry = entry(root, file);
        if (!entry.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "file is too large or is not a text file: " + relative);
        }
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "cannot save resource: " + error.getMessage());
        }
        return read(resourceId(projectId, relative), branchId);
    }

    private String relative(String resourceId) {
        String relative;
        try {
            relative = projects.relativePath(resourceId);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage());
        }
        if (relative.equals(ROOT)) return "";
        if (!relative.startsWith(ROOT + "/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "resourceId must point under /tests/resources/: " + resourceId);
        }
        return relative.substring(ROOT.length() + 1);
    }

    private static String resourceId(String projectId, String path) {
        return "/" + projectId + "/" + ROOT + "/" + path;
    }

    private Path resourcesRoot(String projectId, String branchId) {
        if (projectId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId is required");
        }
        return projects.projectRoot(projectId, branchId).resolve("tests/resources").normalize();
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

    private ResourceEntry entry(Path root, Path file) {
        String path = root.relativize(file).toString().replace('\\', '/');
        long size;
        try {
            size = Files.size(file);
        } catch (IOException error) {
            size = 0;
        }
        String kind = kind(file);
        ResourceEntry entry = new ResourceEntry();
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
            // Treat unreadable files as binary; they cannot be edited anyway.
            return true;
        }
        return false;
    }
}
