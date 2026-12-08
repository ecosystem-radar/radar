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

package com.radar.runner.backend.dockermac.groundstatus.service;

import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.service.EcosystemService;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.orchestrator.runners.model.RunnerComponent;
import com.ecosystems.orchestrator.runners.model.RunnerGroundStatus;
import com.ecosystems.units.model.EcosystemUnit;
import com.radar.runner.backend.dockermac.containerinspector.model.ContainerInfo;
import com.radar.runner.backend.dockermac.containerinspector.service.DockerContainerInspectorService;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RunnerStatusService {

    private final EcosystemService ecosystemService;
    private final DockerContainerInspectorService inspector;

    public RunnerGroundStatus status(String ecosystem) {
        Ecosystem ecosystemModel = ecosystemService.get(ecosystem);
        List<EcosystemUnit> units = List.copyOf(ecosystemModel.getUnits());
        List<RunnerComponent> components = new ArrayList<>();
        for (EcosystemUnit unit : units) {
            UnitDockerComposeDefinition definition = unit.getUnitDefinition()
                    .getUnitDockerComposeDefinitionService()
                    .getUnitDockerComposeDefinition(ecosystem, unit, units);
            ContainerInfo info = inspector.inspect(definition.getContainer());
            components.add(new RunnerComponent(
                    definition.getName(),
                    definition.getType(),
                    definition.getContainer(),
                    info == null ? "missing" : info.getState(),
                    info == null ? "none" : info.getHealth(),
                    info == null ? definition.getImage() : info.getImage(),
                    info == null ? "unknown" : info.getArchitecture(),
                    definition.isHealthchecked()));
        }
        return new RunnerGroundStatus(ecosystem, List.copyOf(components));
    }
}
