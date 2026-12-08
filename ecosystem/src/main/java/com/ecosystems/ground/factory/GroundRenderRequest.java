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

import com.ecosystems.units.service.EcosystemUnitService;
import java.nio.file.Path;
import java.util.List;

/** Everything a caller must provide to render one ecosystem ground. */
public record GroundRenderRequest(
        String projectId,
        String ecosystemName,
        String source,
        Path resourcesDirectory,
        Path groundDirectory,
        Path unitsDirectory,
        List<EcosystemUnitService> unitServices) {
}
