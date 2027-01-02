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
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** Reads ecosystem JSON from every project under the projects root. */
@Repository
@RequiredArgsConstructor
public class EcosystemRepository {

    private static final Pattern ECOSYSTEM_FILE_NAME = Pattern.compile("[a-z0-9][a-z0-9_-]*");

    private final ObjectMapper mapper;
    private final ProjectRepository projects;

    /** Builds an ecosystem from a REST source document and the registered unit services. */
    public Ecosystem fromSource(@NonNull String projectId, @NonNull String name, @NonNull String source,
                                 @NonNull List<EcosystemUnitService> unitServices) {
        try {
            JsonNode document = mapper.readTree(source);
            String displayName = displayName(document);
            JsonNode sections = unitSections(document);
            Set<EcosystemUnit> units = new LinkedHashSet<>();
            sections.fields().forEachRemaining(entry -> {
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
            return new Ecosystem(projectId, name, displayName, units);
        } catch (IOException error) {
            throw new RuntimeException("cannot parse ecosystem: " + error.getMessage(), error);
        }
    }

    /** Returns the unit type/version references declared by an ecosystem source. */
    public Set<EcosystemUnitReference> unitReferences(@NonNull String source) {
        Set<EcosystemUnitReference> references = new LinkedHashSet<>();
        try {
            JsonNode document = mapper.readTree(source);
            JsonNode sections = unitSections(document);
            sections.fields().forEachRemaining(section -> {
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

    /** Reads the user-facing ecosystem name from a source document. */
    public String displayName(@NonNull String source) {
        try {
            return displayName(mapper.readTree(source));
        } catch (IOException error) {
            throw new RuntimeException("cannot parse ecosystem: " + error.getMessage(), error);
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
            JsonNode document = mapper.readTree(next);
            displayName(document);
            unitSections(document);
            Files.writeString(file, next);
            return next;
        } catch (IOException error) {
            throw new RuntimeException("cannot save ecosystem " + ecosystemId + ": " + error.getMessage(), error);
        }
    }

    public String create(@NonNull String ecosystemId, @NonNull String content, @NonNull String branchId) {
        Path file = projects.file(ecosystemId, branchId);
        String projectId = projects.projectId(ecosystemId);
        Path root = definitionsDirectory(projectId, branchId);
        String name = projects.name(file);
        if (!file.startsWith(root) || !file.getFileName().toString().endsWith(".json")
                || !ECOSYSTEM_FILE_NAME.matcher(name).matches()) {
            throw new RuntimeException("invalid ecosystem id: " + ecosystemId);
        }
        if (Files.exists(file)) throw new RuntimeException("ecosystem already exists: " + name);
        String next = content;
        try {
            JsonNode document = mapper.readTree(next);
            displayName(document);
            unitSections(document);
            Files.createDirectories(file.getParent());
            Files.writeString(file, next);
            return next;
        } catch (IOException error) {
            throw new RuntimeException("cannot create ecosystem " + name + ": " + error.getMessage(), error);
        }
    }

    private String displayName(JsonNode document) {
        if (!document.isObject()) {
            throw new RuntimeException("ecosystem document must be a JSON object");
        }
        JsonNode ecosystem = document.get("ecosystem");
        if (ecosystem == null || !ecosystem.isObject()) {
            throw new RuntimeException("ecosystem metadata must be a JSON object");
        }
        JsonNode name = ecosystem.get("name");
        if (name == null || !name.isTextual() || name.asText().isBlank()) {
            throw new RuntimeException("ecosystem.name must be a non-empty string");
        }
        return name.asText();
    }

    private JsonNode unitSections(JsonNode document) {
        if (!document.isObject()) {
            throw new RuntimeException("ecosystem document must be a JSON object");
        }
        JsonNode units = document.get("units");
        if (units == null || !units.isObject()) {
            throw new RuntimeException("units must be a JSON object");
        }
        units.fields().forEachRemaining(section -> {
            if (!section.getValue().isArray()) {
                throw new RuntimeException("unit section \"" + section.getKey() + "\" must be an array");
            }
        });
        return units;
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
                List<Path> files = paths
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .toList();
                for (Path path : files) {
                    String relative = root.relativize(path).toString().replace('\\', '/');
                    try {
                        JsonNode document = mapper.readTree(Files.readString(path));
                        displayName(document);
                        unitSections(document);
                        ecosystems.add(new ProjectEcosystem(
                                "/" + projectId + "/ecosystems/definitions/" + relative,
                                displayName(document)));
                    } catch (IOException error) {
                        throw new RuntimeException("cannot read ecosystem " + path + ": " + error.getMessage(), error);
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("cannot list ecosystems: " + e.getMessage(), e);
            }
        }
        return List.copyOf(ecosystems);
    }
}
