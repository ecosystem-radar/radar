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

package com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.service;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.repository.EcosystemUnitDescriptionRepository;
import com.ecosystems.units.service.EcosystemUnitService;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.FtpServerPaths;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.ground.docker.FtpServerDockerComposeGroundService;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.model.FtpSeedFile;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.model.FtpServerEcosystemUnit;
import com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.model.FtpServerEcosystemUnitDefinition;
import com.ecosystems.units.utils.UnitJson;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;
import org.springframework.stereotype.Service;

@Service
public class FtpServerUnitService implements EcosystemUnitService {

    private final FtpServerEcosystemUnitDefinition definition;
    private final String version;

    public FtpServerUnitService(@NonNull EcosystemUnitDescriptionRepository descriptionsRepository) {
        Map<String, Object> data = descriptionsRepository.load("ftp-server/version_1_0_54X1_0");
        this.version = String.valueOf(data.get("version"));
        var renderer = new FtpServerDockerComposeGroundService();
        this.definition = new FtpServerEcosystemUnitDefinition(
                String.valueOf(data.get("type")),
                String.valueOf(data.get("description")),
                Boolean.TRUE.equals(data.get("healthchecked")),
                String.valueOf(data.getOrDefault("directory", "ftp-server/version_1_0_54X1_0")),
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
            throw new IllegalArgumentException("ftp-server requires a name");
        }
        String username = UnitJson.text(node, "username");
        String password = UnitJson.text(node, "password");
        if (username != null && username.isBlank()) {
            username = null;
        }
        if (username == null && password != null) {
            throw new IllegalArgumentException("ftp-server password requires a username");
        }
        if (username != null) {
            if (!username.matches("[A-Za-z0-9._-]+")) {
                throw new IllegalArgumentException("ftp-server username may contain letters, digits, dots, underscores and hyphens");
            }
            if (password == null || password.isBlank()) {
                throw new IllegalArgumentException("ftp-server password is required when username is set");
            }
            if (password.chars().anyMatch(ch -> ch == '\n' || ch == '\r' || ch < 32 && ch != '\t')) {
                throw new IllegalArgumentException("ftp-server password cannot contain control characters");
            }
        }
        boolean anonymous = node.has("anonymous")
                ? node.path("anonymous").asBoolean(false)
                : username == null;
        if (username == null && !anonymous) {
            throw new IllegalArgumentException("ftp-server requires a username/password or anonymous access");
        }
        List<FtpSeedFile> files = new ArrayList<>();
        Set<String> paths = new HashSet<>();
        node.path("files").forEach(file -> {
            String resource = UnitJson.text(file, "resource");
            String path = UnitJson.text(file, "path");
            if (resource == null || !resource.startsWith("/ecosystems/resources/")) {
                throw new IllegalArgumentException("ftp-server file resource must start with /ecosystems/resources/: " + resource);
            }
            String normalized = FtpServerPaths.remote(path);
            if (!paths.add(normalized)) {
                throw new IllegalArgumentException("ftp-server has duplicate file path: " + normalized);
            }
            files.add(new FtpSeedFile(resource, normalized));
        });
        return new FtpServerEcosystemUnit(name, username, password, anonymous, List.copyOf(files), definition, List.of(tag));
    }
}
