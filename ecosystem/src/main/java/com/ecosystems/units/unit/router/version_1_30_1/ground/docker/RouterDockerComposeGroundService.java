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

package com.ecosystems.units.unit.router.version_1_30_1.ground.docker;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.utils.UnitFile;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitEndpoint;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.dockerservice.version_1_0_0.model.DockerServiceEcosystemUnit;
import com.ecosystems.units.unit.graphqlserver.version_1_0_0.model.GraphqlServerEcosystemUnit;
import com.ecosystems.units.unit.router.version_1_30_1.model.RouterEcosystemUnit;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

@Component
public class RouterDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    public DockerComposeYamlPart createDockerComposeYamlPart(EcosystemUnit unit, UnitRenderContext context) {
        RouterEcosystemUnit router = (RouterEcosystemUnit) unit;
        String directory = unit.getUnitDefinition().getDirectory();
        int containerPort = 4000;
        String configDirectory = "/config";
        String containerName = context.getEcosystem() + "-ground-" + router.getName();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./routers/" + router.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", containerName);
        service.put("restart", "no");
        service.put("volumes", List.of("./routers/" + router.getName() + ":" + configDirectory + ":ro"));
        if (router.getPort() != null) {
            service.put("ports", List.of(router.getPort() + ":" + containerPort));
        }
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD", "curl", "-fsS", "http://127.0.0.1:8088/health"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "2s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "60s");
        service.put("healthcheck", healthcheck);
        Map<String, Object> dependencies = new LinkedHashMap<>();
        for (String name : router.getServices()) {
            UnitEndpoint endpoint = endpoint(context, name);
            dependencies.put(endpoint.getComposeService(),
                    Map.of("condition", endpoint.isDocker() ? "service_healthy" : "service_started"));
        }
        service.put("depends_on", dependencies);
        return new DockerComposeYamlPart(unit.getName(), service, containerName);
    }

    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            String ecosystem, EcosystemUnit unit, Collection<EcosystemUnit> units) {
        String directory = unit.getUnitDefinition().getDirectory();
        return new UnitDockerComposeDefinition(
                unit.getName(),
                unit.getUnitDefinition().getType(),
                unit.getName(),
                ecosystem + "-ground-" + unit.getName(),
                unit.getUnitDefinition().getImageName(),
                true);
    }

    public List<UnitFile> files(EcosystemUnit unit, UnitRenderContext context) {
        RouterEcosystemUnit router = (RouterEcosystemUnit) unit;
        String directory = unit.getUnitDefinition().getDirectory();
        String federationVersion = "=2.3.0";

        Map<String, String> services = new LinkedHashMap<>();
        for (String name : router.getServices()) {
            UnitEndpoint endpoint = endpoint(context, name);
            services.put(endpoint.getName(), endpoint.getUrl());
        }

        List<UnitFile> files = new ArrayList<>(filesFromDirectory(
                context.getUnitsDirectory().resolve(directory),
                "routers/" + router.getName() + "/unit"));
        files.add(new UnitFile("routers/" + router.getName() + "/supergraph.yaml",
                supergraphYaml(router.getName(), services, federationVersion).getBytes(StandardCharsets.UTF_8)));
        files.add(new UnitFile("routers/" + router.getName() + "/subgraphs.txt",
                subgraphs(services).getBytes(StandardCharsets.UTF_8)));
        return files;
    }

    private UnitEndpoint endpoint(UnitRenderContext context, String name) {
        EcosystemUnit unit = context.getUnits().stream()
                .filter(candidate -> candidate.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("router references unknown service " + name));
        if (unit instanceof GraphqlServerEcosystemUnit graphqlServer) {
            return graphqlServer.getEndpoint();
        }
        if (unit instanceof DockerServiceEcosystemUnit dockerService) {
            return dockerService.getEndpoint();
        }
        throw new IllegalStateException("router service must be a docker-service: " + name);
    }

    private List<UnitFile> filesFromDirectory(Path source, String target) {
        if (!Files.isDirectory(source)) {
            return List.of();
        }
        List<UnitFile> files = new ArrayList<>();
        try (var paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                if (!Files.isRegularFile(path)) {
                    continue;
                }
                String relative = source.relativize(path).toString().replace('\\', '/');
                files.add(new UnitFile(target + "/" + relative, Files.readAllBytes(path)));
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot read " + source, error);
        }
        return files;
    }

    private String supergraphYaml(String router, Map<String, String> services, String federationVersion) {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("federation_version", federationVersion);
        Map<String, Object> subgraphs = new LinkedHashMap<>();
        services.forEach((name, url) -> {
            Map<String, Object> subgraph = new LinkedHashMap<>();
            subgraph.put("routing_url", url);
            subgraph.put("schema", Map.of("subgraph_url", url));
            subgraphs.put(name, subgraph);
        });
        config.put("subgraphs", subgraphs);
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        return "# Generated by ecosystem for router \"" + router + "\".\n"
                + new Yaml(options).dump(config);
    }

    private String subgraphs(Map<String, String> services) {
        StringBuilder builder = new StringBuilder();
        services.values().forEach(url -> builder.append(url).append('\n'));
        return builder.toString();
    }

}
