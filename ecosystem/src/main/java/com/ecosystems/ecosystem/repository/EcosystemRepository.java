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

import lombok.NonNull;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.model.EcosystemUnitReference;
import com.ecosystems.ecosystem.model.ProjectEcosystem;
import com.ecosystems.radar.project.ProjectRepository;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.service.EcosystemUnitService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** Reads ecosystem JSON from every project under the projects root. */
@Repository
@RequiredArgsConstructor
public class EcosystemRepository {

    private final ObjectMapper mapper;
    private final ProjectRepository projects;

    /** Builds an ecosystem from a REST source document and the registered unit services. */
    public Ecosystem fromSource(@NonNull String projectId, @NonNull String name, @NonNull String source,
                                 @NonNull List<EcosystemUnitService> unitServices) {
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

    /** Returns the unit type/version references declared by an ecosystem source. */
    public Set<EcosystemUnitReference> unitReferences(@NonNull String source) {
        Set<EcosystemUnitReference> references = new LinkedHashSet<>();
        try {
            JsonNode document = mapper.readTree(source);
            document.fields().forEachRemaining(section -> {
                if (!section.getValue().isArray()) return;
                for (JsonNode unit : section.getValue()) {
                    String type = unit.path("type").asText("");
                    String version = unit.path("version").asText("");
                    if (!type.isBlank() && !version.isBlank()) {
                        references.add(new EcosystemUnitReference(type, version));
                    }
                }
            });
            return references;
        } catch (IOException error) {
            throw new RuntimeException("cannot read ecosystem unit references: " + error.getMessage(), error);
        }
    }

    public String source(@NonNull String ecosystemId, @NonNull String branchId) {
        try { return Files.readString(sourceFile(ecosystemId, branchId)); }
        catch (IOException error) { throw new RuntimeException("cannot read ecosystem " + ecosystemId + ": " + error.getMessage(), error); }
    }

    public String saveSource(@NonNull String ecosystemId, @NonNull String content, @NonNull String branchId) {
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

    public String create(@NonNull String ecosystemId, @NonNull String content, @NonNull String branchId) {
        Path file = projects.file(ecosystemId, branchId);
        String projectId = projects.projectId(ecosystemId);
        String name = projects.name(file);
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

    private Path sourceFile(String ecosystemId, String branchId) {
        Path file = projects.file(ecosystemId, branchId);
        Path root = definitionsDirectory(projects.projectId(ecosystemId), branchId);
        if (file.startsWith(root) && Files.isRegularFile(file)
                && file.getFileName().toString().endsWith(".json")) return file;
        throw new RuntimeException("ecosystem not found: " + ecosystemId);
    }

    private Path definitionsDirectory(String projectId, String branchId) {
        return projects.projectRoot(projectId, branchId).resolve("ecosystems/definitions").normalize();
    }

    public List<ProjectEcosystem> list(@NonNull String branchId) {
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
                                    projects.name(path)));
                        });
            } catch (IOException e) {
                throw new RuntimeException("cannot list ecosystems: " + e.getMessage(), e);
            }
        }
        return List.copyOf(ecosystems);
    }
}
