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

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RunnerCommand {
    private RunnerAction action;
    private String ecosystemId;
    private String ecosystemUnit;
    private int tail;

    public static RunnerCommand start(String ecosystemId) {
        return new RunnerCommand(RunnerAction.START, ecosystemId, null, 0);
    }

    public static RunnerCommand stop(String ecosystemId) {
        return new RunnerCommand(RunnerAction.STOP, ecosystemId, null, 0);
    }

    public static RunnerCommand status(String ecosystemId) {
        return new RunnerCommand(RunnerAction.STATUS, ecosystemId, null, 0);
    }

    public static RunnerCommand logs(String ecosystemId, String ecosystemUnit, int tail) {
        return new RunnerCommand(RunnerAction.LOGS, ecosystemId, ecosystemUnit, tail);
    }

    public static RunnerCommand attachTests(String ecosystemId) {
        return new RunnerCommand(RunnerAction.ATTACH_TESTS, ecosystemId, null, 0);
    }
}
