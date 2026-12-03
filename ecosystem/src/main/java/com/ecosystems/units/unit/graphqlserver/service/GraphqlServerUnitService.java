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

package com.ecosystems.units.unit.graphqlserver.service;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.unit.graphqlserver.ground.docker.GraphqlServerDockerComposeGroundService;
import com.ecosystems.units.unit.graphqlserver.model.GraphqlServerEcosystemUnit;
import com.ecosystems.units.unit.graphqlserver.model.GraphqlServerEcosystemUnitDefinition;
import com.ecosystems.units.unit.ground.UnitEndpoint;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class GraphqlServerUnitService implements EcosystemUnitService {

    private final EcosystemUnitDescriptionRepository descriptionsRepository;
    private final GraphqlServerEcosystemUnitDefinition definition;

    public GraphqlServerUnitService(EcosystemUnitDescriptionRepository descriptionsRepository) {
        this.descriptionsRepository = descriptionsRepository;
        Map<String, Object> data = descriptionsRepository.load("graphql-server");
        var renderer = new GraphqlServerDockerComposeGroundService();
        this.definition = new GraphqlServerEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "graphql-server")),
                renderer,
                renderer);
    }

    @Override
    public EcosystemUnitDefinition getDefinition() {
        return definition;
    }

    @Override
    public String getType() {
        return definition.getType();
    }

    @Override
    public EcosystemUnit fromJson(EcosystemUnitDefinition definition, JsonNode node, String tag) {
        String name = UnitJson.text(node, "name");
        String schema = UnitJson.text(node, "schema");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("graphql-server requires a name");
        }
        if (schema == null || schema.isBlank()) {
            throw new IllegalArgumentException("graphql-server " + name + " requires a schema path");
        }
        List<String> queries = new ArrayList<>();
        node.path("queries").forEach(file -> queries.add(file.asText()));
        Integer port = UnitJson.integer(node, "port");
        UnitEndpoint endpoint = new UnitEndpoint(name, name,
                "http://" + name + ":8080/graphql", false);
        return new GraphqlServerEcosystemUnit(name, schema, List.copyOf(queries),
                port, definition, List.of(tag), endpoint);
    }
}
