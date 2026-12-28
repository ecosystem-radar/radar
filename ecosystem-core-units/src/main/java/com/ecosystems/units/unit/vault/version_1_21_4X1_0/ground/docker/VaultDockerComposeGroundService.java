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

package com.ecosystems.units.unit.vault.version_1_21_4X1_0.ground.docker;

import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.vault.version_1_21_4X1_0.model.VaultEcosystemUnit;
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
import lombok.NonNull;
import org.springframework.stereotype.Component;

@Component
public class VaultDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int DEFAULT_PORT = 8200;
    private static final String DEFAULT_ROOT_TOKEN = "radar-root";

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        VaultEcosystemUnit vault = (VaultEcosystemUnit) unit;
        String container = context.getEcosystem() + "-ground-" + vault.getName();
        int port = vault.getPort() == null ? DEFAULT_PORT : vault.getPort();
        String token = vault.getRootToken() == null || vault.getRootToken().isBlank()
                ? DEFAULT_ROOT_TOKEN : vault.getRootToken();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./vault/" + vault.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", container);
        service.put("restart", "no");

        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("VAULT_DEV_ROOT_TOKEN_ID", token);
        environment.put("VAULT_DEV_LISTEN_ADDRESS", "0.0.0.0:" + port);
        environment.put("VAULT_ADDR", "http://127.0.0.1:" + port);
        service.put("environment", environment);

        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL", "vault status >/dev/null 2>&1"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "3s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(vault.getName(), service, container);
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
        VaultEcosystemUnit vault = (VaultEcosystemUnit) unit;
        Path source = context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory());
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing vault unit directory " + source);
        }
        List<UnitFile> files = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                if (!Files.isRegularFile(path)) continue;
                String relative = source.relativize(path).toString().replace('\\', '/');
                files.add(new UnitFile("vault/" + vault.getName() + "/unit/" + relative,
                        Files.readAllBytes(path)));
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot read vault unit resources " + source, error);
        }
        return files;
    }
}
