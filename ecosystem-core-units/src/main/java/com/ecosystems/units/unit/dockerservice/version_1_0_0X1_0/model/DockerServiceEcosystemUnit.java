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

package com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.model;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import com.ecosystems.units.unit.ground.UnitEndpoint;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor(access = AccessLevel.PUBLIC)
public class DockerServiceEcosystemUnit implements EcosystemUnit {
    private String name;
    private String image;
    private Integer port;
    private List<Mount> mounts;
    private Map<String, String> environment;
    private List<String> command;
    private List<String> dependsOn;
    private Map<String, Object> healthcheck;
    private EcosystemUnitDefinition unitDefinition;
    private List<String> tags;
    private UnitEndpoint endpoint;

    @Data
    @AllArgsConstructor(access = AccessLevel.PUBLIC)
    public static class Mount {
        private String resource;
        private String target;
    }

}
