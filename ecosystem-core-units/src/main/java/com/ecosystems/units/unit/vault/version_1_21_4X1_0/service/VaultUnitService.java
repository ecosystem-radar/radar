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

package com.ecosystems.units.unit.vault.version_1_21_4X1_0.service;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.unit.vault.version_1_21_4X1_0.ground.docker.VaultDockerComposeGroundService;
import com.ecosystems.units.unit.vault.version_1_21_4X1_0.model.VaultEcosystemUnit;
import com.ecosystems.units.unit.vault.version_1_21_4X1_0.model.VaultEcosystemUnitDefinition;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import lombok.NonNull;
import org.springframework.stereotype.Service;

@Service
public class VaultUnitService implements EcosystemUnitService {

    private final VaultEcosystemUnitDefinition definition;
    private final String version;

    public VaultUnitService(@NonNull EcosystemUnitDescriptionRepository descriptionsRepository) {
        Map<String, Object> data = descriptionsRepository.load("vault/version_1_21_4X1_0");
        this.version = String.valueOf(data.get("version"));
        var service = new VaultDockerComposeGroundService();
        this.definition = new VaultEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "vault/version_1_21_4X1_0")),
                service,
                service);
    }

    @Override
    public EcosystemUnitDefinition getDefinition() { return definition; }

    @Override
    public String getType() { return definition.getType(); }

    @Override
    public EcosystemUnit fromJson(@NonNull EcosystemUnitDefinition definition, @NonNull JsonNode node, @NonNull String tag) {
        return new VaultEcosystemUnit(
                UnitJson.text(node, "name"),
                UnitJson.integer(node, "port"),
                UnitJson.text(node, "rootToken"),
                definition,
                List.of(tag));
    }

    @Override
    public String getVersion() {
        return version;
    }
}
