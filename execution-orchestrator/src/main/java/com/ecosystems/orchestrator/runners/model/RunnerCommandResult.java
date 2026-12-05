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

package com.ecosystems.orchestrator.runners.model;

import com.ecosystems.orchestrator.ground.model.UnitLogs;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RunnerCommandResult {
    private boolean success;
    private int exitCode;
    private String message;
    private List<String> output;
    private RunnerGroundStatus groundStatus;
    private UnitLogs logs;

    public static RunnerCommandResult ok(List<String> output) {
        return new RunnerCommandResult(true, 0, "", output, null, null);
    }

    public static RunnerCommandResult failed(String message) {
        return new RunnerCommandResult(false, -1, message, List.of(), null, null);
    }
}
