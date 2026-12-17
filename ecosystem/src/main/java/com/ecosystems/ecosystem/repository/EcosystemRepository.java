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

import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.model.ProjectEcosystem;
import com.ecosystems.radar.project.ProjectRepository;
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
    private final ProjectRepository projects;

    /** Builds an ecosystem from a REST source document and the registered unit services. */
    public Ecosystem fromSource(String projectId, String name, String source,
                                 List<EcosystemUnitService> unitServices) {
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

    public String source(String ecosystemId, String branchId) {
        try { return Files.readString(sourceFile(ecosystemId, branchId)); }
        catch (IOException error) { throw new RuntimeException("cannot read ecosystem " + ecosystemId + ": " + error.getMessage(), error); }
    }

    public String saveSource(String ecosystemId, String content, String branchId) {
        Path file = sourceFile(ecosystemId, branchId);
        String next = content;
        try {
            mapper.readTree(next);
            Files.writeString(file, next);
            return next;
        } catch (IOException error) {
            throw new RuntimeException("cannot save ecosystem " + ecosystemId + ": " + error.getMessage(), error);
        }
    }

    public String create(String ecosystemId, String content, String branchId) {
        Path file = projects.file(ecosystemId, branchId);
        String projectId = projects.projectId(ecosystemId);
        String name = ecosystemName(file);
        Path root = definitionsDirectory(projectId, branchId);
        if (!file.startsWith(root) || !file.getFileName().toString().endsWith(".json")
                || !name.matches("[A-Za-z0-9][A-Za-z0-9_-]*")) {
            throw new RuntimeException("invalid ecosystem id: " + ecosystemId);
        }
        if (Files.exists(file)) throw new RuntimeException("ecosystem already exists: " + name);
        String next = content;
        try {
            mapper.readTree(next);
            Files.createDirectories(file.getParent());
            Files.writeString(file, next);
            return next;
        } catch (IOException error) {
            throw new RuntimeException("cannot create ecosystem " + name + ": " + error.getMessage(), error);
        }
    }

    public void createResourceFolder(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String path = resourceRelative(resourceId);
        Path directory = resourcesDirectory(projectId, branchId);
        Path target = directory.resolve(path).normalize();
        if (!target.startsWith(directory) || target.equals(directory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid resource path: " + resourceId);
        }
        if (Files.exists(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "folder already exists: " + resourceId);
        }
        try {
            Files.createDirectories(target);
        } catch (IOException error) {
            throw new RuntimeException("cannot create resource folder " + resourceId + ": " + error.getMessage(), error);
        }
    }

    public void deleteResourceFolder(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String path = resourceRelative(resourceId);
        Path directory = resourcesDirectory(projectId, branchId);
        Path target = directory.resolve(path).normalize();
        if (!target.startsWith(directory) || target.equals(directory) || !Files.isDirectory(target)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "folder not found: " + resourceId);
        }
        try (Stream<Path> paths = Files.walk(target)) {
            paths.sorted(Comparator.reverseOrder()).forEach(file -> {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException error) {
                    throw new RuntimeException("cannot delete resource folder " + resourceId + ": " + error.getMessage(), error);
                }
            });
        } catch (IOException error) {
            throw new RuntimeException("cannot delete resource folder " + resourceId + ": " + error.getMessage(), error);
        }
    }

    public String saveResource(String resourceId, String content, String branchId) {
        String projectId = projects.projectId(resourceId);
        String path = resourceRelative(resourceId);
        Path directory = resourcesDirectory(projectId, branchId);
        if (path.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "resource path must not be empty");
        }
        Path target = directory.resolve(path).normalize();
        if (!target.startsWith(directory) || target.equals(directory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid resource path: " + resourceId);
        }
        if (Files.isRegularFile(target) && !entry(directory, target).isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "file is too large or is not a text file: " + resourceId);
        }
        try {
            java.nio.file.Files.createDirectories(target.getParent());
            java.nio.file.Files.writeString(target, content);
            return path;
        } catch (IOException error) {
            throw new RuntimeException("cannot save ecosystem resource " + resourceId + ": " + error.getMessage(), error);
        }
    }

    private Path sourceFile(String ecosystemId, String branchId) {
        Path file = projects.file(ecosystemId, branchId);
        Path root = definitionsDirectory(projects.projectId(ecosystemId), branchId);
        if (file.startsWith(root) && Files.isRegularFile(file)
                && file.getFileName().toString().endsWith(".json")) return file;
        throw new RuntimeException("ecosystem not found: " + ecosystemId);
    }

    public String projectId(String ecosystemId) {
        return projects.projectId(ecosystemId);
    }

    private static String ecosystemName(Path file) {
        String name = file.getFileName().toString();
        return name.endsWith(".json") ? name.substring(0, name.length() - 5) : name;
    }

    public List<ResourceEntry> listResources(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String relative = resourceRelative(resourceId);
        if (!relative.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "resourceId must be a resource root: " + resourceId);
        }
        Path directory = resourcesDirectory(projectId, branchId);
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile)
                    .map(path -> {
                        ResourceEntry item = entry(directory, path);
                        item.setResourceId(resourceId(projectId, item.getPath()));
                        return item;
                    })
                    .sorted(Comparator.comparing(ResourceEntry::getPath))
                    .toList();
        } catch (IOException error) {
            throw new RuntimeException("cannot list ecosystem resources: " + error.getMessage(), error);
        }
    }

    public ResourceFile readResource(String resourceId, String branchId) {
        String projectId = projects.projectId(resourceId);
        String path = resourceRelative(resourceId);
        Path directory = resourcesDirectory(projectId, branchId);
        if (path.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "resource path must not be empty");
        }
        Path file = directory.resolve(path).normalize();
        if (!file.startsWith(directory) || file.equals(directory) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "resource not found: " + resourceId);
        }
        ResourceEntry entry = entry(directory, file);
        ResourceFile result = new ResourceFile();
        result.setPath(entry.getPath());
        result.setResourceId(resourceId(projectId, entry.getPath()));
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

    private String resourceRelative(String resourceId) {
        String relative;
        try {
            relative = projects.relativePath(resourceId);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage());
        }
        String root = "ecosystems/resources";
        if (relative.equals(root)) return "";
        if (!relative.startsWith(root + "/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "resourceId must point under /ecosystems/resources/: " + resourceId);
        }
        return relative.substring(root.length() + 1);
    }

    private static String resourceId(String projectId, String path) {
        return "/" + projectId + "/ecosystems/resources/" + path;
    }

    private Path resourcesDirectory(String projectId, String branchId) {
        return projects.projectRoot(projectId, branchId).resolve("ecosystems/resources").normalize();
    }

    private Path definitionsDirectory(String projectId, String branchId) {
        return projects.projectRoot(projectId, branchId).resolve("ecosystems/definitions").normalize();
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

    public List<ProjectEcosystem> list(String branchId) {
        List<ProjectEcosystem> ecosystems = new ArrayList<>();
        for (String projectId : projects.projectIds(branchId)) {
            Path root = definitionsDirectory(projectId, branchId);
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .forEach(path -> {
                            String relative = root.relativize(path).toString().replace('\\', '/');
                            ecosystems.add(new ProjectEcosystem("/" + projectId + "/ecosystems/definitions/" + relative,
                                    ecosystemName(path)));
                        });
            } catch (IOException e) {
                throw new RuntimeException("cannot list ecosystems: " + e.getMessage(), e);
            }
        }
        return List.copyOf(ecosystems);
    }
}
