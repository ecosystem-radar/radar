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

package com.ecosystems.units.unit.dockerservice.version_1_0_0.ground.docker;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.utils.UnitFile;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.unit.dockerservice.version_1_0_0.model.DockerServiceEcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.router.version_1_30_1.model.RouterEcosystemUnit;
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

    public DockerComposeYamlPart createDockerComposeYamlPart(EcosystemUnit unit, UnitRenderContext context) {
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

        List<String> databases = context.getUnits().stream()
                .filter(candidate -> "postgresql-database".equals(candidate.getUnitDefinition().getType()))
                .map(EcosystemUnit::getName).toList();
        List<String> kafka = context.getUnits().stream()
                .filter(candidate -> "kafka".equals(candidate.getUnitDefinition().getType()))
                .map(EcosystemUnit::getName).toList();
        if (!databases.isEmpty() || !kafka.isEmpty()) {
            Map<String, Object> dependencies = new LinkedHashMap<>();
            databases.forEach(name -> dependencies.put(name, Map.of("condition", "service_healthy")));
            kafka.forEach(name -> dependencies.put(name, Map.of("condition", "service_healthy")));
            service.put("depends_on", dependencies);
        }

        boolean usedByRouter = context.getUnits().stream()
                .filter(candidate -> candidate instanceof RouterEcosystemUnit)
                .map(candidate -> (RouterEcosystemUnit) candidate)
                .anyMatch(router -> router.getServices() != null
                        && router.getServices().contains(serviceUnit.getName()));
        if (usedByRouter) {
            int port = serviceUnit.getPort() == null ? 8080 : serviceUnit.getPort();
            Map<String, Object> healthcheck = new LinkedHashMap<>();
            healthcheck.put("test", List.of("CMD", "curl", "-fsS", "-X", "POST",
                    "http://127.0.0.1:" + port + "/graphql",
                    "-H", "Content-Type: application/json",
                    "-d", "{\"query\":\"{ _service { sdl } }\"}"));
            healthcheck.put("interval", "5s");
            healthcheck.put("timeout", "5s");
            healthcheck.put("retries", 60);
            healthcheck.put("start_period", "300s");
            service.put("healthcheck", healthcheck);
        }
        return new DockerComposeYamlPart(serviceUnit.getName(), service, containerName);
    }

    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            String ecosystem, EcosystemUnit unit, Collection<EcosystemUnit> units) {
        DockerServiceEcosystemUnit serviceUnit = (DockerServiceEcosystemUnit) unit;
        boolean usedByRouter = units.stream()
                .filter(candidate -> candidate instanceof RouterEcosystemUnit)
                .map(candidate -> (RouterEcosystemUnit) candidate)
                .anyMatch(router -> router.getServices() != null
                        && router.getServices().contains(serviceUnit.getName()));
        return new UnitDockerComposeDefinition(
                serviceUnit.getName(),
                unit.getUnitDefinition().getType(),
                serviceUnit.getName(),
                ecosystem + "-ground-" + serviceUnit.getName(),
                serviceUnit.getImage(),
                usedByRouter);
    }

    public List<UnitFile> files(EcosystemUnit unit, UnitRenderContext context) {
        DockerServiceEcosystemUnit serviceUnit = (DockerServiceEcosystemUnit) unit;
        List<UnitFile> files = new ArrayList<>();
        for (int i = 0; i < serviceUnit.getMounts().size(); i++) {
            DockerServiceEcosystemUnit.Mount mount = serviceUnit.getMounts().get(i);
            Path source = context.getResourcesDirectory().resolve(mount.getResource()).normalize();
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
