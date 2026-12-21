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

package com.ecosystems.units.unit.s3server.version_4_59X1_0.ground.docker;

import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.model.S3SeedFile;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.model.S3ServerEcosystemUnit;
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
public class S3ServerDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int S3_PORT = 8333;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        S3ServerEcosystemUnit s3 = (S3ServerEcosystemUnit) unit;
        String container = context.getEcosystem() + "-ground-" + s3.getName();
        String target = "s3-servers/" + s3.getName() + "/unit";

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of("context", "./" + target, "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", container);
        service.put("restart", "no");
        service.put("expose", List.of(S3_PORT));

        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("AWS_ACCESS_KEY_ID", s3.getAccessKey());
        environment.put("AWS_SECRET_ACCESS_KEY", s3.getSecretKey());
        if (!s3.getBuckets().isEmpty()) {
            environment.put("RADAR_S3_BUCKETS", String.join(",", s3.getBuckets()));
        }
        service.put("environment", environment);

        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL", "nc -z 127.0.0.1 " + S3_PORT));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "3s");
        healthcheck.put("retries", 60);
        healthcheck.put("start_period", "10s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(s3.getName(), service, container);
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
        S3ServerEcosystemUnit s3 = (S3ServerEcosystemUnit) unit;
        String target = "s3-servers/" + s3.getName() + "/unit";
        List<UnitFile> files = new ArrayList<>(templateFiles(
                context.getUnitsDirectory().resolve(s3.getUnitDefinition().getDirectory()), target));
        for (S3SeedFile file : s3.getFiles()) {
            Path source = context.resource(file.getResource());
            files.add(new UnitFile(target + "/seed/" + file.getBucket() + "/" + file.getKey(), read(source)));
        }
        return files;
    }

    private static byte[] read(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException error) {
            throw new IllegalStateException("cannot read S3 seed file " + path, error);
        }
    }

    private static List<UnitFile> templateFiles(Path source, String target) {
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing S3 server unit directory " + source);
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
            throw new IllegalStateException("cannot read S3 server unit " + source, error);
        }
        return files;
    }
}
