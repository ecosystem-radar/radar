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

package com.ecosystems.units.unit.graphqlserver.version_1_0_0.ground.docker;

import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.graphqlserver.version_1_0_0.model.GraphqlServerEcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.utils.UnitFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
public class GraphqlServerDockerComposeGroundService
        implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int CONTAINER_PORT = 8080;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(EcosystemUnit unit, UnitRenderContext context) {
        GraphqlServerEcosystemUnit server = (GraphqlServerEcosystemUnit) unit;
        String containerName = context.getEcosystem() + "-ground-" + server.getName();
        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./graphql-servers/" + server.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", containerName);
        service.put("restart", "no");
        service.put("volumes", List.of(
                "./graphql-servers/" + server.getName() + "/schema.graphql:/config/schema.graphql:ro",
                "./graphql-servers/" + server.getName() + "/queries:/config/queries:ro"));
        if (server.getPort() != null) {
            service.put("ports", List.of(server.getPort() + ":" + CONTAINER_PORT));
        }
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD", "python", "-c",
                "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8080/health', timeout=2)"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "2s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "10s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(server.getName(), service, containerName);
    }

    @Override
    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            String ecosystem, EcosystemUnit unit, Collection<EcosystemUnit> units) {
        GraphqlServerEcosystemUnit server = (GraphqlServerEcosystemUnit) unit;
        return new UnitDockerComposeDefinition(
                server.getName(),
                unit.getUnitDefinition().getType(),
                server.getName(),
                ecosystem + "-ground-" + server.getName(),
                unit.getUnitDefinition().getImageName(),
                unit.getUnitDefinition().isHealthchecked());
    }

    @Override
    public List<UnitFile> files(EcosystemUnit unit, UnitRenderContext context) {
        GraphqlServerEcosystemUnit server = (GraphqlServerEcosystemUnit) unit;
        List<UnitFile> files = new ArrayList<>(templateFiles(
                context.getUnitsDirectory().resolve(server.getUnitDefinition().getDirectory()),
                "graphql-servers/" + server.getName() + "/unit"));
        Path resources = context.getResourcesDirectory();
        files.add(new UnitFile(
                "graphql-servers/" + server.getName() + "/schema.graphql",
                read(resources.resolve(server.getSchema()))));
        for (String query : server.getQueries()) {
            Path source = resources.resolve(query).normalize();
            files.add(new UnitFile(
                    "graphql-servers/" + server.getName() + "/queries/" + source.getFileName(),
                    read(source)));
        }
        return files;
    }

    private static byte[] read(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException error) {
            throw new IllegalStateException("cannot read GraphQL server file " + path, error);
        }
    }

    private static List<UnitFile> templateFiles(Path source, String target) {
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing GraphQL server unit directory " + source);
        }
        List<UnitFile> files = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                if (!Files.isRegularFile(path)) {
                    continue;
                }
                String relative = source.relativize(path).toString().replace('\\', '/');
                files.add(new UnitFile(target + "/" + relative, Files.readAllBytes(path)));
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot read GraphQL server unit " + source, error);
        }
        return files;
    }
}
