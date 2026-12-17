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

package com.ecosystems.units.unit.ground;

import com.ecosystems.units.model.EcosystemUnit;
import java.nio.file.Path;
import java.util.Set;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;

/** All shared facts the unit render services need. */
@Data
@AllArgsConstructor(access = AccessLevel.PUBLIC)
public class UnitRenderContext {
    private String ecosystem;
    private Path resourcesDirectory;
    private Path previousGroundDirectory;
    private Path unitsDirectory;
    private Set<EcosystemUnit> units;

    /** Resolves a project-relative resource path against the shared ecosystem resources directory. */
    public Path resource(String path) {
        String prefix = "/ecosystems/resources/";
        if (path == null || !path.startsWith(prefix)) {
            throw new IllegalStateException("resource path must start with " + prefix + ": " + path);
        }
        Path root = resourcesDirectory.toAbsolutePath().normalize();
        Path target = root.resolve(path.substring(prefix.length())).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalStateException("resource path escapes ecosystem resources: " + path);
        }
        return target;
    }
}
