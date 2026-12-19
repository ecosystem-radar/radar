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

package com.ecosystems.units.unit.grpcserver.version_1_0_0X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.unit.grpcserver.version_1_0_0X1_0.model.GrpcServerEcosystemUnit;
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
public class GrpcServerDockerComposeGroundService
        implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    private static final int CONTAINER_PORT = 50051;

    @Override
    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        GrpcServerEcosystemUnit server = (GrpcServerEcosystemUnit) unit;
        String containerName = context.getEcosystem() + "-ground-" + server.getName();
        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./grpc-servers/" + server.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", containerName);
        service.put("restart", "no");
        service.put("environment", Map.of("GRPC_SERVICE", server.getService()));
        if (server.getPort() != null) {
            service.put("ports", List.of(server.getPort() + ":" + CONTAINER_PORT));
        }
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD", "python", "-c",
                "import socket; socket.create_connection(('127.0.0.1', 50051), 2)"));
        healthcheck.put("interval", "2s");
        healthcheck.put("timeout", "2s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "5s");
        service.put("healthcheck", healthcheck);
        return new DockerComposeYamlPart(server.getName(), service, containerName);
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
        Path source = context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory());
        if (!Files.isDirectory(source)) {
            throw new IllegalStateException("missing gRPC server unit directory " + source);
        }
        List<UnitFile> files = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                if (!Files.isRegularFile(path)) continue;
                String relative = source.relativize(path).toString().replace('\\', '/');
                files.add(new UnitFile("grpc-servers/" + unit.getName() + "/unit/" + relative,
                        Files.readAllBytes(path)));
            }
        } catch (IOException error) {
            throw new IllegalStateException("cannot read gRPC server unit " + source, error);
        }
        return files;
    }
}
