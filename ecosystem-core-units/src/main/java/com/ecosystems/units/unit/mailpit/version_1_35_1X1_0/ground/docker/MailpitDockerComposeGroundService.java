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

package com.ecosystems.units.unit.mailpit.version_1_35_1X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.mailpit.version_1_35_1X1_0.model.MailpitEcosystemUnit;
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
public class MailpitDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        MailpitEcosystemUnit mailpit = (MailpitEcosystemUnit) unit;
        String type = unit.getUnitDefinition().getType();
        String container = context.getEcosystem() + "-ground-" + mailpit.getName();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./mailpit/" + mailpit.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", container);
        service.put("restart", "no");
        service.put("expose", List.of(1025, 8025));

        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("MP_MAX_MESSAGES", "5000");
        environment.put("MP_SMTP_AUTH_ACCEPT_ANY", "1");
        environment.put("MP_SMTP_AUTH_ALLOW_INSECURE", "1");
        environment.put("MP_DISABLE_VERSION_CHECK", "true");
        service.put("environment", environment);

        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL",
                "wget -qO- http://127.0.0.1:8025/api/v1/info >/dev/null && nc -z 127.0.0.1 1025"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "3s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(mailpit.getName(), service, container);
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
        Path source = context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory());
        return templateFiles(source, "mailpit/" + unit.getName() + "/unit");
    }

    private static List<UnitFile> templateFiles(Path source, String target) {
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing mailpit unit directory " + source);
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
