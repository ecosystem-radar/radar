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

package com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.service;

import lombok.NonNull;
import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.ground.docker.PostgresDockerComposeGroundService;
import com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.model.PostgresEcosystemUnit;
import com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.model.PostgresEcosystemUnitDefinition;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import org.springframework.stereotype.Service;

@Service
public class PostgresUnitService implements EcosystemUnitService {
    private final EcosystemUnitDescriptionRepository descriptionsRepository;
    private final PostgresEcosystemUnitDefinition definition;
    private final String version;

    public PostgresUnitService(@NonNull EcosystemUnitDescriptionRepository descriptionsRepository) {
        this.descriptionsRepository = descriptionsRepository;
        Map<String, Object> data = descriptionsRepository.load("postgresql-database/version_17X1_0");
        this.version = String.valueOf(data.get("version"));
        var postgresDockerComposeService = new PostgresDockerComposeGroundService();
        this.definition = new PostgresEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "postgresql-database/version_17X1_0")),
                postgresDockerComposeService,
                postgresDockerComposeService);
    }

    public EcosystemUnitDefinition getDefinition() { return definition; }
    public String getType() { return definition.getType(); }

    public EcosystemUnit fromJson(@NonNull EcosystemUnitDefinition definition, @NonNull JsonNode node, @NonNull String tag) {
        return new PostgresEcosystemUnit(UnitJson.text(node, "name"), UnitJson.text(node, "database"),
                UnitJson.text(node, "username"), UnitJson.text(node, "password"),
                UnitJson.integer(node, "port"), definition, List.of(tag));
    }

    public String getVersion() {
        return version;
    }

}
