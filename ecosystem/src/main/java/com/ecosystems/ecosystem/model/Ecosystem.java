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

package com.ecosystems.ecosystem.model;

import com.ecosystems.units.model.EcosystemUnit;
import java.util.Set;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;

/** An ecosystem has a technical file id, a display name and a set of units. */
@Data
@AllArgsConstructor(access = AccessLevel.PUBLIC)
public class Ecosystem {
    private String projectId;
    private String id;
    private String name;
    private Set<EcosystemUnit> units;
}
