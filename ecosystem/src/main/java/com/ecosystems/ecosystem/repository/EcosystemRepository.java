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

package com.ecosystems.ecosystem.repository;

import com.ecosystems.EcosystemProperties;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.model.ProjectEcosystem;
import com.ecosystems.ecosystem.model.ResourceEntry;
import com.ecosystems.ecosystem.model.ResourceFile;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.service.EcosystemUnitService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

/** Reads ecosystem JSON from every project under the projects root. */
@Repository
@RequiredArgsConstructor
public class EcosystemRepository {

    /** Resources above this size are not shown in the browser editor. */
    private static final long MAX_EDITABLE_BYTES = 1024L * 1024L;
    private static final Set<String> IMAGE = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "tif", "tiff", "avif", "heic");
    private static final Set<String> AUDIO = Set.of(
            "mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "wma");
    private static final Set<String> BINARY = Set.of(
            "pdf", "zip", "gz", "tgz", "tar", "7z", "rar", "jar", "class", "bin", "exe", "dll",
            "so", "dylib", "woff", "woff2", "ttf", "otf", "eot", "doc", "docx", "xls", "xlsx",
            "ppt", "pptx", "mp4", "mov", "avi", "webm");

    private final ObjectMapper mapper;
    private final EcosystemProperties properties;
    private final List<EcosystemUnitService> unitServices;

    @Autowired(required = false)
    private com.ecosystems.ecosystem.ProjectDirectoryResolver resolver;

    /** Builds an ecosystem from a REST source document and the registered unit services. */
    public Ecosystem fromSource(String projectId, String name, String source) {
        try {
            JsonNode document = mapper.readTree(source);
            Set<EcosystemUnit> units = new LinkedHashSet<>();
            document.fields().forEachRemaining(entry -> {
                if (!entry.getValue().isArray()) return;
                String tag = entry.getKey();
                for (JsonNode node : entry.getValue()) {
                    String type = node.path("type").asText(null);
                    if (type == null || type.isBlank()) {
                        throw new RuntimeException("unit in section \"" + tag + "\" has no type");
                    }
                    String version = node.path("version").asText(null);
                    if (version == null || version.isBlank()) {
                        throw new RuntimeException("unit in section \"" + tag + "\" has no version");
                    }
                    EcosystemUnitService service = unitServices.stream()
                            .filter(candidate -> type.equals(candidate.getType())
                                    && version.equals(candidate.getVersion()))
                            .findFirst()
                            .orElseThrow(() -> new RuntimeException(
                                    "unknown unit type/version: " + type + " " + version));
                    units.add(service.fromJson(service.getDefinition(), node, tag));
                }
            });
            return new Ecosystem(projectId, name, units);
        } catch (IOException error) {
            throw new RuntimeException("cannot parse ecosystem " + name + ": " + error.getMessage(), error);
        }
    }

    /** Resolves the owning project without constructing the unit graph. */
    public String projectIdFor(String name) {
        return projectId(sourceFile(name));
    }

    public String source(String name) {
        return source(name, null);
    }

    public String source(String name, String projectId) {
        try { return Files.readString(sourceFile(name, projectId)); }
        catch (IOException error) { throw new RuntimeException("cannot read ecosystem " + name + ": " + error.getMessage(), error); }
    }

    public String saveSource(String name, String content) {
        return saveSource(name, content, null);
    }

    public String saveSource(String name, String content, String projectId) {
        Path file = sourceFile(name, projectId);
        String next = content == null ? "" : content;
        try {
            mapper.readTree(next);
            Files.writeString(file, next);
            return next;
        } catch (IOException error) {
            throw new RuntimeException("cannot save ecosystem " + name + ": " + error.getMessage(), error);
        }
    }

    public void delete(String name) {
        Path file = sourceFile(name);
        Path directory = file.getParent();
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try { Files.delete(path); }
                catch (IOException e) { throw new RuntimeException("cannot delete ecosystem " + name + ": " + e.getMessage(), e); }
            });
        } catch (IOException e) {
            throw new RuntimeException("cannot delete ecosystem " + name + ": " + e.getMessage(), e);
        }
    }

    public String create(String name, String content, String projectId) {
        String project = projectId == null || projectId.isBlank() ? "00000000-0000-0000-0000-000000000001" : projectId;
        Path root = workspaceRoot(project).resolve("ecosystems").normalize();
        Path directory = root.resolve(name).normalize();
        if (!directory.startsWith(root) || directory.equals(root)
                || !directory.getFileName().toString().matches("[A-Za-z0-9][A-Za-z0-9_-]*")) {
            throw new RuntimeException("invalid ecosystem name: " + name);
        }
        Path file = directory.resolve(directory.getFileName() + ".json").normalize();
        if (Files.exists(file)) throw new RuntimeException("ecosystem already exists: " + name);
        String next = content == null ? "" : content;
        try {
            mapper.readTree(next);
            Files.createDirectories(directory);
            Files.writeString(file, next);
            return next;
        } catch (IOException error) {
            throw new RuntimeException("cannot create ecosystem " + name + ": " + error.getMessage(), error);
        }
    }

    public void createResourceFolder(String ecosystem, String path) {
        createResourceFolder(ecosystem, path, null);
    }

    public void createResourceFolder(String ecosystem, String path, String projectId) {
        Path directory = resourcesDirectory(ecosystem, projectId);
        Path target = directory.resolve(path == null ? "" : path).normalize();
        if (!target.startsWith(directory) || target.equals(directory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid resource path: " + path);
        }
        if (Files.exists(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "folder already exists: " + path);
        }
        try {
            Files.createDirectories(target);
        } catch (IOException error) {
            throw new RuntimeException("cannot create resource folder " + path + ": " + error.getMessage(), error);
        }
    }

    public void deleteResourceFolder(String ecosystem, String path) {
        deleteResourceFolder(ecosystem, path, null);
    }

    public void deleteResourceFolder(String ecosystem, String path, String projectId) {
        Path directory = resourcesDirectory(ecosystem, projectId);
        Path target = directory.resolve(path == null ? "" : path).normalize();
        if (!target.startsWith(directory) || target.equals(directory) || !Files.isDirectory(target)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "folder not found: " + path);
        }
        try (Stream<Path> paths = Files.walk(target)) {
            paths.sorted(Comparator.reverseOrder()).forEach(file -> {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException error) {
                    throw new RuntimeException("cannot delete resource folder " + path + ": " + error.getMessage(), error);
                }
            });
        } catch (IOException error) {
            throw new RuntimeException("cannot delete resource folder " + path + ": " + error.getMessage(), error);
        }
    }

    public String saveResource(String ecosystem, String path, String content) {
        return saveResource(ecosystem, path, content, null);
    }

    public String saveResource(String ecosystem, String path, String content, String projectId) {
        Path directory = resourcesDirectory(ecosystem, projectId);
        if (path == null || path.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "resource path must not be empty");
        }
        Path target = directory.resolve(path).normalize();
        if (!target.startsWith(directory) || target.equals(directory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid resource path: " + path);
        }
        if (Files.isRegularFile(target) && !entry(directory, target).isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "file is too large or is not a text file: " + path);
        }
        try {
            java.nio.file.Files.createDirectories(target.getParent());
            java.nio.file.Files.writeString(target, content == null ? "" : content);
            return path;
        } catch (IOException error) {
            throw new RuntimeException("cannot save ecosystem resource " + path + ": " + error.getMessage(), error);
        }
    }

    private Path sourceFile(String name) {
        return sourceFile(name, null);
    }

    private Path sourceFile(String name, String projectId) {
        if (projectId != null && !projectId.isBlank()) {
            Path root = workspaceRoot(projectId).resolve("ecosystems").normalize();
            Path directory = root.resolve(name).normalize();
            Path file = directory.resolve(name + ".json").normalize();
            if (file.startsWith(directory) && Files.isRegularFile(file)) return file;
            throw new RuntimeException("ecosystem not found: " + projectId + "/" + name);
        }
        for (ProjectEcosystem item : list()) {
            if (!item.getName().equals(name)) continue;
            Path directory = workspaceRoot(item.getProjectId()).resolve("ecosystems").resolve(name).normalize();
            Path file = directory.resolve(name + ".json").normalize();
            if (file.startsWith(directory) && Files.isRegularFile(file)) return file;
        }
        throw new RuntimeException("ecosystem not found: " + name);
    }

    private String projectId(Path file) {
        Path absolute = file.toAbsolutePath().normalize();
        if (resolver != null) {
            for (String project : resolver.projectIds()) {
                Path projectRoot = resolver.projectRoot(project).orElse(null);
                if (projectRoot == null) continue;
                Path normalizedRoot = projectRoot.toAbsolutePath().normalize();
                if (!absolute.startsWith(normalizedRoot)) continue;
                Path relative = normalizedRoot.relativize(absolute);
                if (relative.getNameCount() >= 3 && relative.getName(0).toString().equals(".drafts")) {
                    return project + "/.drafts/" + relative.getName(1);
                }
                return project;
            }
        }
        Path root = properties.getEcosystemsDirectory().toAbsolutePath().normalize();
        Path relative = root.relativize(absolute);
        return relative.getName(0).toString();
    }

    public List<ResourceEntry> listResources(String ecosystem) {
        return listResources(ecosystem, null);
    }

    public List<ResourceEntry> listResources(String ecosystem, String projectId) {
        Path directory = resourcesDirectory(ecosystem, projectId);
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .map(path -> entry(directory, path))
                    .sorted(Comparator.comparing(ResourceEntry::getPath))
                    .toList();
        } catch (IOException error) {
            throw new RuntimeException("cannot list ecosystem resources: " + error.getMessage(), error);
        }
    }

    public ResourceFile readResource(String ecosystem, String path) {
        return readResource(ecosystem, path, null);
    }

    public ResourceFile readResource(String ecosystem, String path, String projectId) {
        Path directory = resourcesDirectory(ecosystem, projectId);
        if (path == null || path.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "resource path must not be empty");
        }
        Path file = directory.resolve(path).normalize();
        if (!file.startsWith(directory) || file.equals(directory) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "resource not found: " + path);
        }
        ResourceEntry entry = entry(directory, file);
        ResourceFile result = new ResourceFile();
        result.setPath(entry.getPath());
        result.setSize(entry.getSize());
        result.setKind(entry.getKind());
        result.setEditable(entry.isEditable());
        if (entry.isEditable()) {
            try {
                result.setContent(Files.readString(file, StandardCharsets.UTF_8));
            } catch (IOException error) {
                throw new RuntimeException(
                        "cannot read ecosystem resource " + path + ": " + error.getMessage(), error);
            }
        }
        return result;
    }

    private Path resourcesDirectory(String ecosystem) {
        return resourcesDirectory(ecosystem, null);
    }

    private Path resourcesDirectory(String ecosystem, String projectId) {
        return sourceFile(ecosystem, projectId).getParent().resolve("resources").normalize();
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
            return true;
        }
        return false;
    }

    public List<ProjectEcosystem> list() {
        List<ProjectEcosystem> ecosystems = new ArrayList<>();
        for (String workspace : workspaceIds()) {
            Path ecosystemsRoot = workspaceRoot(workspace).resolve("ecosystems").normalize();
            if (!Files.isDirectory(ecosystemsRoot)) continue;
            try (Stream<Path> paths = Files.list(ecosystemsRoot)) {
                paths.filter(Files::isDirectory)
                        .filter(path -> Files.isRegularFile(path.resolve(path.getFileName() + ".json")))
                        .sorted()
                        .forEach(path -> ecosystems.add(new ProjectEcosystem(workspace, path.getFileName().toString())));
            } catch (IOException e) {
                throw new RuntimeException("cannot list ecosystems: " + e.getMessage(), e);
            }
        }
        return List.copyOf(ecosystems);
    }

    private List<String> workspaceIds() {
        if (resolver == null) {
            Path root = properties.getEcosystemsDirectory().toAbsolutePath().normalize();
            if (!Files.isDirectory(root)) return List.of();
            try (Stream<Path> paths = Files.list(root)) {
                return paths.filter(Files::isDirectory).map(path -> path.getFileName().toString()).sorted().toList();
            } catch (IOException e) {
                throw new RuntimeException("cannot list projects: " + e.getMessage(), e);
            }
        }
        List<String> ids = new ArrayList<>();
        for (String project : resolver.projectIds()) {
            ids.add(project);
            Path root = resolver.projectRoot(project).orElse(null);
            if (root == null) continue;
            Path drafts = root.resolve(".drafts").normalize();
            if (!Files.isDirectory(drafts)) continue;
            try (Stream<Path> paths = Files.list(drafts)) {
                paths.filter(Files::isDirectory).sorted()
                        .forEach(path -> ids.add(project + "/.drafts/" + path.getFileName()));
            } catch (IOException e) {
                throw new RuntimeException("cannot list drafts: " + e.getMessage(), e);
            }
        }
        return ids;
    }

    private Path workspaceRoot(String workspaceId) {
        String normalized = workspaceId == null ? "" : workspaceId.replace('\\', '/');
        if (resolver == null) {
            return properties.getEcosystemsDirectory().toAbsolutePath().normalize().resolve(normalized).normalize();
        }
        int slash = normalized.indexOf('/');
        String project = slash < 0 ? normalized : normalized.substring(0, slash);
        Path root = resolver.projectRoot(project)
                .orElseThrow(() -> new RuntimeException("project not found: " + project));
        if (slash >= 0) {
            root = root.resolve(normalized.substring(slash + 1)).normalize();
            if (!root.startsWith(resolver.projectRoot(project).orElseThrow().toAbsolutePath().normalize())) {
                throw new RuntimeException("invalid workspace: " + workspaceId);
            }
        }
        return root.toAbsolutePath().normalize();
    }
}
