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

package com.ecosystems.units.unit.mongodb.version_7X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.mongodb.version_7X1_0.model.MongoEcosystemUnit;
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
public class MongoDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int DEFAULT_PORT = 27017;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        MongoEcosystemUnit mongo = (MongoEcosystemUnit) unit;
        String container = context.getEcosystem() + "-ground-" + mongo.getName();
        int port = mongo.getPort() == null ? DEFAULT_PORT : mongo.getPort();
        String database = mongo.getDatabase() == null || mongo.getDatabase().isBlank()
                ? "radar" : mongo.getDatabase();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./databases/" + mongo.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", container);
        service.put("restart", "no");
        service.put("command", List.of("mongod", "--bind_ip_all", "--port", String.valueOf(port)));
        service.put("environment", Map.of(
                "MONGO_INITDB_DATABASE", database,
                "MONGO_PORT", port));
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL",
                "mongosh --quiet --port " + port + " --eval \"db.adminCommand('ping').ok\" | grep 1"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "5s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(mongo.getName(), service, container);
    }

    @Override
    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            @NonNull String ecosystem, @NonNull EcosystemUnit unit, @NonNull Collection<EcosystemUnit> units) {
        return new UnitDockerComposeDefinition(
                unit.getName(),
                unit.getUnitDefinition().getType(),
                unit.getName(),
                ecosystem + "-ground-" + unit.getName(),
                unit.getUnitDefinition().getImageName(),
                true);
    }

    @Override
    public List<UnitFile> files(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        return filesFromDirectory(
                context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory()),
                "databases/" + unit.getName() + "/unit");
    }

    private List<UnitFile> filesFromDirectory(Path source, String target) {
        if (!Files.isDirectory(source)) {
            return List.of();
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
            throw new IllegalStateException("cannot read " + source, error);
        }
        return files;
    }
}
