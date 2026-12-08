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

import com.ecosystems.orchestrator.runners.model.RunnerComponent;
import com.ecosystems.orchestrator.runners.model.RunnerGroundStatus;
import com.radar.runner.backend.dockermac.containerinspector.service.DockerContainerInspectorService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RunnerStatusService {

    private final DockerContainerInspectorService inspector;

    public RunnerGroundStatus status(String ecosystem) {
        List<RunnerComponent> components = inspector.groundContainers(ecosystem).stream()
                .map(container -> new RunnerComponent(
                        container.name(),
                        container.type(),
                        container.name(),
                        container.state(),
                        container.health(),
                        container.image(),
                        container.architecture(),
                        container.healthchecked()))
                .toList();
        return new RunnerGroundStatus(ecosystem, components);
    }
}
