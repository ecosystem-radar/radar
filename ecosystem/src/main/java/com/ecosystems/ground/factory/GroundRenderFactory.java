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

package com.ecosystems.ground.factory;

import com.ecosystems.EcosystemProperties;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.repository.EcosystemRepository;
import com.ecosystems.ground.model.Ground;
import com.ecosystems.ground.repository.GroundRepository;
import com.ecosystems.ground.service.GroundService;
import com.ecosystems.ecosystem.ProjectDirectoryResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The rendering composition root. Callers provide downloaded source/resources
 * and the unit services for that ground; this class owns the repository and
 * service wiring.
 */
@RequiredArgsConstructor
public class GroundRenderFactory {

    private final ObjectMapper mapper;

    public Ground render(GroundRenderRequest request) {
        EcosystemProperties properties = new EcosystemProperties();
        properties.setGroundDirectory(request.groundDirectory());
        properties.setUnitsDirectory(request.unitsDirectory());
        properties.setEcosystemsDirectory(request.resourcesDirectory());

        ProjectDirectoryResolver resolver = new ProjectDirectoryResolver() {
            @Override
            public List<String> projectIds() {
                return List.of(request.projectId());
            }

            @Override
            public Optional<Path> projectRoot(String projectId) {
                Path root = properties.getEcosystemsDirectory().toAbsolutePath().normalize();
                return request.projectId().equals(projectId) && Files.isDirectory(root)
                        ? Optional.of(root) : Optional.empty();
            }
        };
        EcosystemRepository repository = new EcosystemRepository(
                mapper, properties, request.unitServices(), resolver);
        Ecosystem ecosystem = repository.fromSource(
                request.projectId(), request.ecosystemName(), request.source());
        GroundRepository grounds = new GroundRepository(properties);
        GroundService service = new GroundService(grounds, properties);
        return service.render(ecosystem, request.resourcesDirectory());
    }
}
