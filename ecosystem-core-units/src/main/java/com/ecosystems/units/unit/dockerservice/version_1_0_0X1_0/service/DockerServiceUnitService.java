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

package com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.service;

import lombok.NonNull;
import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.ground.docker.DockerServiceDockerComposeGroundService;
import com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.model.DockerServiceEcosystemUnit;
import com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.model.DockerServiceEcosystemUnitDefinition;
import com.ecosystems.units.unit.ground.UnitEndpoint;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import org.springframework.stereotype.Service;

@Service
public class DockerServiceUnitService implements EcosystemUnitService {

    private final EcosystemUnitDescriptionRepository descriptionsRepository;
    private final DockerServiceEcosystemUnitDefinition definition;
    private final String version;

    public DockerServiceUnitService(@NonNull EcosystemUnitDescriptionRepository descriptionsRepository) {
        this.descriptionsRepository = descriptionsRepository;
        Map<String, Object> data = descriptionsRepository.load("docker-service/version_1_0_0X1_0");
        this.version = String.valueOf(data.get("version"));
        var dockerServiceDockerComposeService = new DockerServiceDockerComposeGroundService();
        this.definition = new DockerServiceEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "docker-service/version_1_0_0X1_0")),
                dockerServiceDockerComposeService,
                dockerServiceDockerComposeService);
    }

    public EcosystemUnitDefinition getDefinition() { return definition; }
    public String getType() { return definition.getType(); }

    public EcosystemUnit fromJson(@NonNull EcosystemUnitDefinition definition, @NonNull JsonNode node, @NonNull String tag) {
        List<DockerServiceEcosystemUnit.Mount> mounts = new ArrayList<>();
        node.path("mounts").forEach(mount -> mounts.add(new DockerServiceEcosystemUnit.Mount(
                UnitJson.text(mount, "resource"), UnitJson.text(mount, "target"))));
        Map<String, String> environment = new LinkedHashMap<>();
        JsonNode environmentNode = node.path("environment");
        if (environmentNode.isObject()) {
            environmentNode.fields().forEachRemaining(entry ->
                    environment.put(entry.getKey(), entry.getValue().asText()));
        } else if (environmentNode.isArray()) {
            for (JsonNode item : environmentNode) {
                String value = item.asText();
                int separator = value.indexOf('=');
                if (separator > 0) {
                    environment.put(value.substring(0, separator), value.substring(separator + 1));
                }
            }
        }
        List<String> command = new ArrayList<>();
        if (node.path("command").isArray()) {
            node.path("command").forEach(item -> command.add(item.asText()));
        }
        List<String> dependsOn = new ArrayList<>();
        if (node.path("dependsOn").isArray()) {
            node.path("dependsOn").forEach(item -> dependsOn.add(item.asText()));
        }
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        JsonNode healthcheckNode = node.path("healthcheck");
        if (healthcheckNode.isObject()) {
            JsonNode testNode = healthcheckNode.path("test");
            if (testNode.isArray()) {
                List<String> test = new ArrayList<>();
                testNode.forEach(item -> test.add(item.asText()));
                healthcheck.put("test", test);
            } else if (testNode.isTextual()) {
                healthcheck.put("test", testNode.asText());
            }
            for (String key : List.of("interval", "timeout", "start_period", "start_interval")) {
                String value = UnitJson.text(healthcheckNode, key);
                if (value != null) healthcheck.put(key, value);
            }
            Integer retries = UnitJson.integer(healthcheckNode, "retries");
            if (retries != null) healthcheck.put("retries", retries);
        }
        String name = UnitJson.text(node, "name");
        Integer port = UnitJson.integer(node, "port");
        int published = port == null ? 8080 : port;
        UnitEndpoint endpoint = new UnitEndpoint(name, name,
                "http://" + name + ":" + published, true);
        return new DockerServiceEcosystemUnit(name, UnitJson.text(node, "image"),
                port, mounts, environment, command, dependsOn, healthcheck, definition, List.of(tag), endpoint);
    }

    public String getVersion() {
        return version;
    }

}
