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

package com.ecosystems.units.unit.chromiumbrowser.version_1_0_0X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.chromiumbrowser.version_1_0_0X1_0.model.ChromiumBrowserEcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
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
public class ChromiumBrowserDockerComposeGroundService
        implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int CDP_PORT = 9222;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        ChromiumBrowserEcosystemUnit browser = (ChromiumBrowserEcosystemUnit) unit;
        String type = unit.getUnitDefinition().getType();
        String containerName = context.getEcosystem() + "-ground-" + browser.getName();
        int port = browser.getPort() == null ? CDP_PORT : browser.getPort();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./chromium-browsers/" + browser.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", containerName);
        service.put("restart", "no");
        service.put("shm_size", "2gb");
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL",
                "wget -q -O /dev/null http://127.0.0.1:" + port + "/json/version"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "10s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(browser.getName(), service, containerName);
    }

    @Override
    public UnitDockerComposeDefinition getUnitDockerComposeDefinition(
            @NonNull String ecosystem, @NonNull EcosystemUnit unit, @NonNull Collection<EcosystemUnit> units) {
        String type = unit.getUnitDefinition().getType();
        return new UnitDockerComposeDefinition(
                unit.getName(),
                type,
                unit.getName(),
                ecosystem + "-ground-" + unit.getName(),
                unit.getUnitDefinition().getImageName(),
                unit.getUnitDefinition().isHealthchecked());
    }

    @Override
    public List<UnitFile> files(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        Path source = context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory());
        if (!Files.isDirectory(source)) {
            return List.of();
        }
        List<UnitFile> files = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                if (!Files.isRegularFile(path)) continue;
                String relative = source.relativize(path).toString().replace('\\', '/');
                files.add(new UnitFile(
                        "chromium-browsers/" + unit.getName() + "/unit/" + relative,
                        Files.readAllBytes(path)));
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot read chromium browser unit " + source, error);
        }
        return files;
    }
}
