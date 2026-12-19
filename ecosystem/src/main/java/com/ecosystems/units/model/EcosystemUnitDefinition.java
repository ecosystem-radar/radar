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

package com.ecosystems.units.model;

import com.ecosystems.ground.service.UnitDockerComposeDefinitionService;
import com.ecosystems.ground.service.UnitDockerComposeRenderService;

/** Definition/type of a unit, loaded from its description.yaml. */
public interface EcosystemUnitDefinition {
    String getType();
    String getDescription();
    boolean isHealthchecked();
    String getDirectory();

    default String getImageName() {
        // Docker repository names are lowercase; the extension version keeps its
        // uppercase X in catalogs and imports.
        return ("radar_unit_" + getDirectory().replace('/', '_')).toLowerCase(java.util.Locale.ROOT)
                + ":local";
    }
    UnitDockerComposeRenderService getDockerComposeRenderService();
    UnitDockerComposeDefinitionService getUnitDockerComposeDefinitionService();
}
