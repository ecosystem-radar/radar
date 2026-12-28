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

package com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.utils.UnitFile;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.model.DockerServiceEcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DockerServiceDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        DockerServiceEcosystemUnit serviceUnit = (DockerServiceEcosystemUnit) unit;
        String containerName = context.getEcosystem() + "-ground-" + serviceUnit.getName();
        Map<String, Object> service = new LinkedHashMap<>();
        service.put("image", serviceUnit.getImage());
        service.put("container_name", containerName);
        service.put("restart", "no");

        List<String> volumes = new ArrayList<>();
        for (int i = 0; i < serviceUnit.getMounts().size(); i++) {
            DockerServiceEcosystemUnit.Mount mount = serviceUnit.getMounts().get(i);
            String file = Path.of(mount.getResource()).getFileName().toString();
            volumes.add("./services/" + serviceUnit.getName() + "/mount-" + i + "-" + file
                    + ":" + mount.getTarget() + ":ro");
        }
        if (!volumes.isEmpty()) {
            service.put("volumes", volumes);
        }
        if (serviceUnit.getEnvironment() != null && !serviceUnit.getEnvironment().isEmpty()) {
            service.put("environment", serviceUnit.getEnvironment());
        }
        if (serviceUnit.getCommand() != null && !serviceUnit.getCommand().isEmpty()) {
            service.put("command", serviceUnit.getCommand());
        }
        if (serviceUnit.getHealthcheck() != null && !serviceUnit.getHealthcheck().isEmpty()) {
            service.put("healthcheck", serviceUnit.getHealthcheck());
        }

        List<String> databases = context.getUnits().stream()
                .filter(candidate -> "postgresql-database".equals(candidate.getUnitDefinition().getType()))
                .map(EcosystemUnit::getName).toList();
        List<String> kafka = context.getUnits().stream()
                .filter(candidate -> "kafka".equals(candidate.getUnitDefinition().getType()))
                .map(EcosystemUnit::getName).toList();
        Map<String, Object> dependencies = new LinkedHashMap<>();
        databases.forEach(name -> dependencies.put(name, Map.of("condition", "service_healthy")));
        kafka.forEach(name -> dependencies.put(name, Map.of("condition", "service_healthy")));
        if (serviceUnit.getDependsOn() != null) {
            for (String name : serviceUnit.getDependsOn()) {
                EcosystemUnit target = context.getUnits().stream()
                        .filter(candidate -> candidate.getName().equals(name))
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException(
                                "docker-service " + serviceUnit.getName()
                                        + " depends on unknown unit " + name));
                dependencies.put(name, Map.of("condition",
                        target.getUnitDefinition().isHealthchecked() ? "service_healthy" : "service_started"));
            }
        }
        if (!dependencies.isEmpty()) {
            service.put("depends_on", dependencies);
        }

        return new DockerComposeYamlPart(serviceUnit.getName(), service, containerName);
    }

    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            @NonNull String ecosystem, @NonNull EcosystemUnit unit, @NonNull Collection<EcosystemUnit> units) {
        DockerServiceEcosystemUnit serviceUnit = (DockerServiceEcosystemUnit) unit;
        return new UnitDockerComposeDefinition(
                serviceUnit.getName(),
                unit.getUnitDefinition().getType(),
                serviceUnit.getName(),
                ecosystem + "-ground-" + serviceUnit.getName(),
                serviceUnit.getImage(),
                false);
    }

    public List<UnitFile> files(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        DockerServiceEcosystemUnit serviceUnit = (DockerServiceEcosystemUnit) unit;
        List<UnitFile> files = new ArrayList<>();
        for (int i = 0; i < serviceUnit.getMounts().size(); i++) {
            DockerServiceEcosystemUnit.Mount mount = serviceUnit.getMounts().get(i);
            Path source = context.resource(mount.getResource());
            try {
                String file = source.getFileName().toString();
                files.add(new UnitFile("services/" + serviceUnit.getName() + "/mount-" + i + "-" + file,
                        Files.readAllBytes(source)));
            } catch (IOException error) {
                throw new IllegalStateException("cannot read mount " + mount.getResource(), error);
            }
        }
        return files;
    }
}
