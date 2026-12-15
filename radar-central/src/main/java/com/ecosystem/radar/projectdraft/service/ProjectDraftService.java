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

package com.ecosystem.radar.projectdraft.service;

import com.ecosystem.radar.project.config.ProjectsProperties;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.repository.ProjectRepository;
import com.ecosystem.radar.projectdraft.dto.ProjectDraftChangeDto;
import com.ecosystem.radar.projectdraft.entity.ProjectDraftEntity;
import com.ecosystem.radar.projectdraft.model.ProjectDraft;
import com.ecosystem.radar.projectdraft.repository.ProjectDraftRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectDraftService {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._ -]+");
    private static final Set<String> SKIP = Set.of(".git", ".radar", ".env", "node_modules", "target", "build", ".gradle", ".idea");

    private final ProjectDraftRepository repository;
    private final ProjectRepository projectRepository;
    private final ProjectIntegrationRepository integrationRepository;
    private final ProjectsProperties properties;
    private final GitProjectService gitProjectService;

    @Transactional(readOnly = true)
    public List<ProjectDraft> list(String projectId) {
        return repository.findByProject_IdOrderByUpdatedAtDesc(projectId).stream().map(this::toModel).toList();
    }

    public ProjectDraft create(String projectId, String requestedName) {
        ProjectEntity project = findProject(projectId);
        String name = name(requestedName, nextName(projectId));
        if (repository.existsByProject_IdAndName(projectId, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A draft with this name already exists");
        }

        Path source = projectSource(project);
        if (!Files.isDirectory(source)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project folder does not exist");
        }
        String folder = ".drafts/" + UUID.randomUUID();
        Path target = draftRoot(project, folder);
        if (!target.startsWith(source)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid draft folder");
        }
        try {
            copyTree(source, target);
        } catch (IOException error) {
            deleteTree(target);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot copy project into draft", error);
        }

        try {
            Instant now = Instant.now();
            ProjectDraftEntity entity = new ProjectDraftEntity();
            entity.setProject(project);
            entity.setName(name);
            entity.setFolder(folder);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            return toModel(repository.save(entity));
        } catch (RuntimeException error) {
            deleteTree(target);
            throw error;
        }
    }

    public ProjectDraft rename(String projectId, UUID draftId, String requestedName) {
        ProjectDraftEntity entity = findDraft(projectId, draftId);
        String name = name(requestedName, entity.getName());
        if (!name.equals(entity.getName()) && repository.existsByProject_IdAndName(projectId, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A draft with this name already exists");
        }
        entity.setName(name);
        entity.setUpdatedAt(Instant.now());
        return toModel(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<ProjectDraftChangeDto> changes(String projectId, UUID draftId) {
        ProjectDraftEntity entity = findDraft(projectId, draftId);
        ProjectEntity project = findProject(projectId);
        Path source = projectSource(project);
        Path draft = draftRoot(findProject(projectId), entity.getFolder());
        Map<String, Path> before = files(source);
        Map<String, Path> after = files(draft);
        Set<String> paths = new java.util.TreeSet<>();
        paths.addAll(before.keySet());
        paths.addAll(after.keySet());
        List<ProjectDraftChangeDto> changes = new ArrayList<>();
        for (String path : paths) {
            Path left = before.get(path);
            Path right = after.get(path);
            String status;
            if (left == null) {
                status = "ADDED";
            } else if (right == null) {
                status = "DELETED";
            } else {
                try {
                    status = Files.mismatch(left, right) == -1L ? null : "MODIFIED";
                } catch (IOException error) {
                    status = "MODIFIED";
                }
            }
            if (status != null) changes.add(new ProjectDraftChangeDto(path, status, kind(path)));
        }
        return changes;
    }

    public void delete(String projectId, UUID draftId) {
        ProjectDraftEntity entity = findDraft(projectId, draftId);
        deleteTree(draftRoot(findProject(projectId), entity.getFolder()));
        repository.delete(entity);
    }

    public String apply(String projectId, UUID draftId) {
        ProjectDraftEntity entity = findDraft(projectId, draftId);
        ProjectEntity project = findProject(projectId);
        Path source = projectSource(project);
        Path draft = draftRoot(findProject(projectId), entity.getFolder());
        if (!Files.isDirectory(draft)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Draft folder does not exist");
        }
        boolean git = integrationRepository.findByProject_Id(projectId)
                .map(integration -> "git".equals(integration.getType()))
                .orElse(false);
        String mergeRequest = null;
        if (git) {
            mergeRequest = gitProjectService.applyDraftAndCreateMergeRequest(
                    projectId, draftId, draft, source, entity.getName());
        } else {
            try {
                replaceContents(draft, source);
            } catch (IOException error) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot apply draft", error);
            }
        }
        deleteTree(draft);
        repository.delete(entity);
        return mergeRequest;
    }

    private ProjectEntity findProject(String projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    private ProjectDraftEntity findDraft(String projectId, UUID draftId) {
        return repository.findByIdAndProject_Id(draftId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft not found"));
    }

    private String nextName(String projectId) {
        return "Draft " + (repository.findByProject_IdOrderByUpdatedAtDesc(projectId).size() + 1);
    }

    private String name(String requested, String fallback) {
        String value = requested == null || requested.isBlank() ? fallback : requested.trim();
        if (value.isBlank() || value.length() > 120 || !NAME.matcher(value).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid draft name");
        }
        return value;
    }

    private Path projectsRoot() {
        return Path.of(properties.getDirectory()).toAbsolutePath().normalize();
    }

    private Path draftRoot(ProjectEntity project, String folder) {
        Path source = projectSource(project);
        Path target = source.resolve(folder).normalize();
        if (!target.startsWith(source)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid draft folder");
        }
        return target;
    }

    private Path projectSource(ProjectEntity project) {
        Path root = projectsRoot();
        return integrationRepository.findByProject_Id(project.getId())
                .map(ProjectIntegrationEntity::getIntegrationParameters)
                .map(parameters -> parameters == null ? null : parameters.get("path"))
                .filter(path -> path != null && path.isTextual())
                .map(JsonNode::asText)
                .map(path -> {
                    Path configured = Path.of(path);
                    return configured.isAbsolute() ? configured : root.resolve(configured);
                })
                .orElse(root.resolve(project.getName()))
                .toAbsolutePath()
                .normalize();
    }

    private ProjectDraft toModel(ProjectDraftEntity entity) {
        ProjectDraft model = new ProjectDraft();
        model.setId(entity.getId());
        model.setProjectId(entity.getProject().getId());
        model.setName(entity.getName());
        model.setFolder(entity.getFolder());
        model.setCreatedAt(entity.getCreatedAt());
        model.setUpdatedAt(entity.getUpdatedAt());
        return model;
    }

    private String safe(String value) {
        return value == null ? "project" : value.replaceAll("[^A-Za-z0-9._-]+", "-").toLowerCase();
    }

    private Map<String, Path> files(Path root) {
        Map<String, Path> files = new TreeMap<>();
        if (!Files.isDirectory(root)) return files;
        try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> !Files.isSymbolicLink(path))
                    .forEach(path -> {
                        Path relative = root.relativize(path);
                        if (!skipped(relative)) files.put(relative.toString().replace('\\', '/'), path);
                    });
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot compare draft", error);
        }
        return files;
    }

    private String kind(String path) {
        if (path.startsWith("tests/features/")) return "feature";
        if (path.startsWith("tests/plans/")) return "plan";
        if (path.startsWith("tests/resources/") || path.contains("/resources/")) return "resource";
        if (path.startsWith("ecosystems/")) return "ecosystem";
        return "file";
    }

    private void copyTree(Path source, Path target) throws IOException {
        Files.createDirectories(target);
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.toList()) {
                Path relative = source.relativize(path);
                if (relative.toString().isEmpty() || skipped(relative)) continue;
                Path destination = target.resolve(relative).normalize();
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else if (Files.isRegularFile(path) && !Files.isSymbolicLink(path)) {
                    Files.createDirectories(destination.getParent());
                    Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private void replaceContents(Path draft, Path target) throws IOException {
        if (!Files.isDirectory(target)) Files.createDirectories(target);
        Set<Path> desired = new HashSet<>();
        try (Stream<Path> paths = Files.walk(draft)) {
            paths.forEach(path -> {
                Path relative = draft.relativize(path);
                if (!relative.toString().isEmpty()) desired.add(relative);
            });
        }
        try (Stream<Path> paths = Files.walk(target)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                Path relative = target.relativize(path);
                if (relative.toString().isEmpty() || skipped(relative) || desired.contains(relative)) return;
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best effort: a read-only or locked file keeps the draft available.
                }
            });
        }
        copyTree(draft, target);
    }

    private boolean skipped(Path relative) {
        for (Path part : relative) {
            String name = part.toString();
            if (SKIP.contains(name) || name.startsWith(".")) return true;
        }
        return false;
    }

    private void deleteTree(Path root) {
        if (!Files.exists(root)) return;
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best effort cleanup.
                }
            });
        } catch (IOException ignored) {
            // Best effort cleanup.
        }
    }
}
