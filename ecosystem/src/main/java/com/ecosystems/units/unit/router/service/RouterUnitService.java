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

package com.ecosystems.units.unit.router.service;

import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.unit.router.ground.docker.RouterDockerComposeGroundService;
import com.ecosystems.units.unit.router.model.RouterEcosystemUnit;
import com.ecosystems.units.unit.router.model.RouterEcosystemUnitDefinition;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import org.springframework.stereotype.Service;

@Service
public class RouterUnitService implements EcosystemUnitService {
    private final EcosystemUnitDescriptionRepository descriptionsRepository;
    private final RouterEcosystemUnitDefinition definition;

    public RouterUnitService(EcosystemUnitDescriptionRepository descriptionsRepository) {
        this.descriptionsRepository = descriptionsRepository;
        Map<String, Object> data = descriptionsRepository.load("runtime-graphql-federation-router");
        var routerDockerComposeService = new RouterDockerComposeGroundService();
        this.definition = new RouterEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "runtime-graphql-federation-router")),
                routerDockerComposeService,
                routerDockerComposeService);
    }

    public EcosystemUnitDefinition getDefinition() { return definition; }
    public String getType() { return definition.getType(); }

    public EcosystemUnit fromJson(EcosystemUnitDefinition definition, JsonNode node, String tag) {
        List<String> services = new ArrayList<>();
        node.path("services").forEach(service -> services.add(service.asText()));
        return new RouterEcosystemUnit(UnitJson.text(node, "name"), UnitJson.integer(node, "port"),
                services, definition, List.of(tag));
    }

}
