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

package com.ecosystems.units.unit.s3server.version_4_59X1_0.service;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.S3ServerPaths;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.ground.docker.S3ServerDockerComposeGroundService;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.model.S3SeedFile;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.model.S3ServerEcosystemUnit;
import com.ecosystems.units.unit.s3server.version_4_59X1_0.model.S3ServerEcosystemUnitDefinition;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;
import org.springframework.stereotype.Service;

@Service
public class S3ServerUnitService implements EcosystemUnitService {

    private final S3ServerEcosystemUnitDefinition definition;
    private final String version;

    public S3ServerUnitService(@NonNull EcosystemUnitDescriptionRepository descriptionsRepository) {
        Map<String, Object> data = descriptionsRepository.load("s3-server/version_4_59X1_0");
        this.version = String.valueOf(data.get("version"));
        var renderer = new S3ServerDockerComposeGroundService();
        this.definition = new S3ServerEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "s3-server/version_4_59X1_0")),
                renderer,
                renderer);
    }

    @Override
    public EcosystemUnitDefinition getDefinition() {
        return definition;
    }

    @Override
    public String getType() {
        return definition.getType();
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public EcosystemUnit fromJson(@NonNull EcosystemUnitDefinition definition, @NonNull JsonNode node, @NonNull String tag) {
        String name = UnitJson.text(node, "name");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("s3-server requires a name");
        }
        String accessKey = credential(UnitJson.text(node, "accessKey"), "accessKey");
        String secretKey = credential(UnitJson.text(node, "secretKey"), "secretKey");
        Set<String> buckets = new LinkedHashSet<>();
        node.path("buckets").forEach(value -> {
            if (!value.isTextual()) {
                throw new IllegalArgumentException("s3-server buckets must contain strings");
            }
            buckets.add(S3ServerPaths.bucket(value.asText()));
        });
        List<S3SeedFile> files = new ArrayList<>();
        Set<String> paths = new HashSet<>();
        node.path("files").forEach(file -> {
            String resource = UnitJson.text(file, "resource");
            String bucket = UnitJson.text(file, "bucket");
            String key = UnitJson.text(file, "key");
            if (resource == null || !resource.startsWith("/ecosystems/resources/")) {
                throw new IllegalArgumentException("s3-server file resource must start with /ecosystems/resources/: " + resource);
            }
            String normalizedBucket = S3ServerPaths.bucket(bucket);
            String normalizedKey = S3ServerPaths.key(key);
            String path = normalizedBucket + "/" + normalizedKey;
            if (!paths.add(path)) {
                throw new IllegalArgumentException("s3-server has duplicate object path: " + path);
            }
            buckets.add(normalizedBucket);
            files.add(new S3SeedFile(resource, normalizedBucket, normalizedKey));
        });
        return new S3ServerEcosystemUnit(name, accessKey, secretKey, List.copyOf(buckets),
                List.copyOf(files), definition, List.of(tag));
    }

    private static String credential(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("s3-server requires " + name);
        }
        if (value.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
            throw new IllegalArgumentException("s3-server " + name + " cannot contain control characters");
        }
        return value;
    }
}
