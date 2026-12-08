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

package com.ecosystems.ground.service;

import com.ecosystems.EcosystemProperties;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.service.EcosystemService;
import com.ecosystems.ground.model.Ground;
import com.ecosystems.ground.repository.GroundRepository;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.utils.UnitFile;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * Iterates ecosystem units and asks each unit's render service for its compose
 * part and files. This class does not know unit types.
 */
@Service
@RequiredArgsConstructor
public class GroundService {

    private static final Logger log = LoggerFactory.getLogger(GroundService.class);

    private final EcosystemService ecosystemService;
    private final GroundRepository groundRepository;
    private final EcosystemProperties properties;

    public List<String> cleanup() {
        Set<String> current = ecosystemService.list().stream()
                .map(Ecosystem::getName)
                .collect(Collectors.toSet());
        List<String> removed = new java.util.ArrayList<>();
        for (Path directory : groundRepository.listGrounds()) {
            String name = directory.getFileName().toString();
            if (!current.contains(name)) {
                groundRepository.delete(name);
                removed.add(name);
            }
        }
        return List.copyOf(removed);
    }

    public Ground render(String name) {
        Ecosystem ecosystem = ecosystemService.get(name);
        if (ecosystem == null) {
            throw new IllegalStateException("cannot load ecosystem " + name);
        }
        Path resources = properties.getEcosystemsDirectory().toAbsolutePath().normalize()
                .resolve(ecosystem.getProjectId()).resolve("ecosystems").resolve(name).resolve("resources");
        return render(ecosystem, resources);
    }

    /** Renders a downloaded ecosystem using the unit services currently registered. */
    public Ground render(Ecosystem ecosystem, Path resources) {
        String name = ecosystem.getName();
        Path groundRoot = properties.getGroundDirectory().toAbsolutePath().normalize();
        Path target = groundRoot.resolve(name);
        Path rendering = groundRoot.resolve("." + name + ".rendering");
        UnitRenderContext context = new UnitRenderContext(
                name, resources, target, properties.getUnitsDirectory().toAbsolutePath().normalize(),
                ecosystem.getUnits());

        deleteRecursively(rendering);
        try {
            Files.createDirectories(rendering);
            Map<String, Object> composeYamlPartByServiceType = new LinkedHashMap<>();

            for (EcosystemUnit unit : ecosystem.getUnits()) {
                var renderer = unit.getUnitDefinition().getDockerComposeRenderService();
                DockerComposeYamlPart part = renderer.createDockerComposeYamlPart(unit, context);
                part.getService().put("labels", Map.of(
                        "radar.unit.type", unit.getUnitDefinition().getType(),
                        "radar.unit.name", unit.getName(),
                        "radar.unit.healthchecked", String.valueOf(unit.getUnitDefinition().isHealthchecked())));
                composeYamlPartByServiceType.put(part.getServiceName(), part.getService());
                for (UnitFile file : renderer.files(unit, context)) {
                    Path destination = rendering.resolve(file.getPath()).normalize();
                    if (!destination.startsWith(rendering)) {
                        throw new IllegalStateException("unit file escapes ground: " + file.getPath());
                    }
                    Files.createDirectories(destination.getParent());
                    Files.write(destination, file.getContent());
                }
            }

            Map<String, Object> compose = new LinkedHashMap<>();
            compose.put("name", name + "-ground");
            compose.put("services", composeYamlPartByServiceType);
            DumperOptions options = new DumperOptions();
            options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            String yaml = "# Generated by ecosystem for ecosystem \"" + name + "\".\n"
                    + "# Start the mock ground with: docker compose up -d\n"
                    + new Yaml(options).dump(compose);
            Files.writeString(rendering.resolve("docker-compose.yml"), yaml, StandardCharsets.UTF_8);

            deleteRecursively(target);
            Files.move(rendering, target);
            log.info("Generated ground for ecosystem {} at {} ({} unit(s))",
                    name, target, ecosystem.getUnits().size());
            return new Ground(name, target, target.resolve("docker-compose.yml"),
                    name + "-ground_default");
        } catch (IOException error) {
            throw new IllegalStateException("cannot render ground for " + name + ": " + error.getMessage(), error);
        }
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot clear " + root, error);
        }
    }
}
