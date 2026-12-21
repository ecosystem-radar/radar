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

package com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.ground.docker;

import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.model.FtpSeedFile;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.model.FtpServerEcosystemUnit;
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
import lombok.NonNull;
import org.springframework.stereotype.Component;

@Component
public class FtpServerDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int FTP_PORT = 2100;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        FtpServerEcosystemUnit ftp = (FtpServerEcosystemUnit) unit;
        String container = context.getEcosystem() + "-ground-" + ftp.getName();
        String target = "ftp-servers/" + ftp.getName() + "/unit";

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of("context", "./" + target, "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", container);
        service.put("restart", "no");
        service.put("expose", List.of(FTP_PORT));

        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("RADAR_FTP_ANONYMOUS", String.valueOf(ftp.isAnonymous()));
        if (ftp.getUsername() != null) {
            environment.put("RADAR_FTP_USERNAME", ftp.getUsername());
            environment.put("RADAR_FTP_PASSWORD", ftp.getPassword());
        }
        // The image otherwise makes an external lookup for its public address.
        environment.put("PASSIVE_IP", ftp.getName());
        service.put("environment", environment);

        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL", "nc -z 127.0.0.1 " + FTP_PORT));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "5s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(ftp.getName(), service, container);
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
                unit.getUnitDefinition().isHealthchecked());
    }

    @Override
    public List<UnitFile> files(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        FtpServerEcosystemUnit ftp = (FtpServerEcosystemUnit) unit;
        String target = "ftp-servers/" + ftp.getName() + "/unit";
        List<UnitFile> files = new ArrayList<>(templateFiles(
                context.getUnitsDirectory().resolve(ftp.getUnitDefinition().getDirectory()), target));
        for (FtpSeedFile file : ftp.getFiles()) {
            Path source = context.resource(file.getResource());
            files.add(new UnitFile(target + "/seed/" + file.getPath(), read(source)));
        }
        return files;
    }

    private static byte[] read(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException error) {
            throw new IllegalStateException("cannot read FTP seed file " + path, error);
        }
    }

    private static List<UnitFile> templateFiles(Path source, String target) {
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing FTP server unit directory " + source);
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
            throw new IllegalStateException("cannot read FTP server unit " + source, error);
        }
        return files;
    }
}
