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

package com.ecosystems.units.unit.redis.version_7.ground.docker;

import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.redis.version_7.model.RedisEcosystemUnit;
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
public class RedisDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int DEFAULT_PORT = 6379;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(EcosystemUnit unit, UnitRenderContext context) {
        RedisEcosystemUnit redis = (RedisEcosystemUnit) unit;
        String type = unit.getUnitDefinition().getType();
        String container = context.getEcosystem() + "-ground-" + redis.getName();
        int port = redis.getPort() == null ? DEFAULT_PORT : redis.getPort();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./redis/" + redis.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", container);
        service.put("restart", "no");

        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("REDIS_PORT", port);
        String prefill = redis.getPrefill();
        if (prefill != null && !prefill.isBlank()) {
            String file = Path.of(prefill).getFileName().toString();
            environment.put("PREFILL_FILE", "/config/" + file);
            service.put("volumes", List.of(
                    "./redis/" + redis.getName() + "/prefill/" + file + ":/config/" + file + ":ro"));
        }
        service.put("environment", environment);

        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL",
                "redis-cli -p " + port + " ping >/dev/null && test -f /tmp/prefill.done"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "3s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(redis.getName(), service, container);
    }

    @Override
    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            String ecosystem, EcosystemUnit unit, Collection<EcosystemUnit> units) {
        String type = unit.getUnitDefinition().getType();
        return new UnitDockerComposeDefinition(
                unit.getName(),
                type,
                unit.getName(),
                ecosystem + "-ground-" + unit.getName(),
                unit.getUnitDefinition().getImageName(),
                true);
    }

    @Override
    public List<UnitFile> files(EcosystemUnit unit, UnitRenderContext context) {
        RedisEcosystemUnit redis = (RedisEcosystemUnit) unit;
        List<UnitFile> files = new ArrayList<>(templateFiles(
                context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory()),
                "redis/" + redis.getName() + "/unit"));
        String prefill = redis.getPrefill();
        if (prefill != null && !prefill.isBlank()) {
            Path root = context.getResourcesDirectory().toAbsolutePath().normalize();
            Path source = root.resolve(prefill).normalize();
            if (!source.startsWith(root) || !Files.isRegularFile(source)) {
                throw new IllegalStateException("redis prefill resource not found: " + prefill);
            }
            files.add(new UnitFile(
                    "redis/" + redis.getName() + "/prefill/" + source.getFileName(),
                    read(source)));
        }
        return files;
    }

    private static byte[] read(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException error) {
            throw new IllegalStateException("cannot read redis prefill " + path, error);
        }
    }

    private static List<UnitFile> templateFiles(Path source, String target) {
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing redis unit directory " + source);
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
