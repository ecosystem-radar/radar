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

package com.radar.runner.testing.model;

import com.ecosystems.ground.model.Ground;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NonNull;

/** One active ground session owned by the runner. */
@Data
@AllArgsConstructor
public class GroundSession {
    @NonNull
    private String id;
    @NonNull
    private String branchId;
    @NonNull
    private String ecosystem;
    @NonNull
    private Ground ground;
    @NonNull
    private Instant startedAt;

    public String getNetwork() {
        return ground.getNetwork();
    }
}
