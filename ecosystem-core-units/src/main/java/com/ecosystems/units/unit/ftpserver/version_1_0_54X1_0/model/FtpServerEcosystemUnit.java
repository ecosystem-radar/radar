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

package com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.model;

import com.ecosystems.units.model.EcosystemUnit;
import com.ecosystems.units.model.EcosystemUnitDefinition;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.ToString;

/** A Pure-FTPd server unit with one optional authenticated user and optional anonymous access. */
@Data
@AllArgsConstructor(access = AccessLevel.PUBLIC)
public class FtpServerEcosystemUnit implements EcosystemUnit {
    private String name;
    private String username;
    @ToString.Exclude
    private String password;
    private boolean anonymous;
    private List<FtpSeedFile> files;
    private EcosystemUnitDefinition unitDefinition;
    private List<String> tags;
}
