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

package com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.utils.UnitFile;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.model.PostgresEcosystemUnit;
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
public class PostgresDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        PostgresEcosystemUnit db = (PostgresEcosystemUnit) unit;
        String type = unit.getUnitDefinition().getType();
        String containerName = context.getEcosystem() + "-ground-" + db.getName();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./databases/" + db.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", containerName);
        service.put("restart", "no");
        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("POSTGRES_DB", db.getDatabase() == null ? db.getName().replace('-', '_') : db.getDatabase());
        environment.put("POSTGRES_USER", db.getUsername() == null ? "radar" : db.getUsername());
        environment.put("POSTGRES_PASSWORD", db.getPassword() == null ? "radar" : db.getPassword());
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL", "pg_isready -U " + environment.get("POSTGRES_USER")
                + " -d " + environment.get("POSTGRES_DB")));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "5s");
        service.put("environment", environment);
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(unit.getName(), service, containerName);
    }

    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            @NonNull String ecosystem, @NonNull EcosystemUnit unit, @NonNull Collection<EcosystemUnit> units) {
        String type = unit.getUnitDefinition().getType();
        return new UnitDockerComposeDefinition(
                unit.getName(),
                type,
                unit.getName(),
                ecosystem + "-ground-" + unit.getName(),
                unit.getUnitDefinition().getImageName(),
                true);
    }

    public List<UnitFile> files(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        PostgresEcosystemUnit db = (PostgresEcosystemUnit) unit;
        Path directory = context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory());
        return filesFromDirectory(directory, "databases/" + db.getName() + "/unit");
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
}
