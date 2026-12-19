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

package com.ecosystems.units.unit.kafka.version_3_9_0X1_0.ground.docker;

import lombok.NonNull;
import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.utils.UnitFile;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;
import com.ecosystems.units.unit.ground.DockerComposeYamlPart;
import com.ecosystems.units.unit.ground.UnitRenderContext;
import com.ecosystems.units.unit.kafka.version_3_9_0X1_0.model.KafkaEcosystemUnit;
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
public class KafkaDockerComposeGroundService implements UnitDockerComposeRenderService, UnitDockerComposeDefinitionService {

    public DockerComposeYamlPart createDockerComposeYamlPart(@NonNull EcosystemUnit unit, @NonNull UnitRenderContext context) {
        KafkaEcosystemUnit kafka = (KafkaEcosystemUnit) unit;
        String type = unit.getUnitDefinition().getType();
        int port = kafka.getPort() == null ? 9092 : kafka.getPort();
        String containerName = context.getEcosystem() + "-ground-" + kafka.getName();

        Map<String, Object> service = new LinkedHashMap<>();
        service.put("build", Map.of(
                "context", "./kafka/" + kafka.getName() + "/unit",
                "dockerfile", "Dockerfile"));
        service.put("image", unit.getUnitDefinition().getImageName());
        service.put("container_name", containerName);
        service.put("restart", "no");
        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("CLUSTER_ID", "MkU3OEVBNTcwNTJENDM2Qk");
        environment.put("KAFKA_NODE_ID", "1");
        environment.put("KAFKA_PROCESS_ROLES", "broker,controller");
        environment.put("KAFKA_LISTENERS", "PLAINTEXT://:" + port + ",CONTROLLER://:9093");
        environment.put("KAFKA_ADVERTISED_LISTENERS", "PLAINTEXT://" + kafka.getName() + ":" + port);
        environment.put("KAFKA_CONTROLLER_LISTENER_NAMES", "CONTROLLER");
        environment.put("KAFKA_LISTENER_SECURITY_PROTOCOL_MAP", "CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT");
        environment.put("KAFKA_CONTROLLER_QUORUM_VOTERS", "1@localhost:9093");
        environment.put("KAFKA_INTER_BROKER_LISTENER_NAME", "PLAINTEXT");
        environment.put("KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR", "1");
        environment.put("KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR", "1");
        environment.put("KAFKA_TRANSACTION_STATE_LOG_MIN_ISR", "1");
        environment.put("KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS", "0");
        environment.put("KAFKA_NUM_PARTITIONS", "1");
        environment.put("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "true");
        Map<String, Object> healthcheck = new LinkedHashMap<>();
        healthcheck.put("test", List.of("CMD-SHELL",
                "/opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:"
                        + port + " >/dev/null 2>&1"));
        healthcheck.put("interval", "5s");
        healthcheck.put("timeout", "10s");
        healthcheck.put("retries", 30);
        healthcheck.put("start_period", "15s");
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
        KafkaEcosystemUnit kafka = (KafkaEcosystemUnit) unit;
        Path directory = context.getUnitsDirectory().resolve(unit.getUnitDefinition().getDirectory());
        return filesFromDirectory(directory, "kafka/" + kafka.getName() + "/unit");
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
