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

package com.ecosystems.orchestrator.ground.controller;

import com.ecosystems.orchestrator.ground.exception.UnitNotFoundException;
import com.ecosystems.orchestrator.ground.model.ComponentStatus;
import com.ecosystems.orchestrator.ground.model.GroundStatus;
import com.ecosystems.orchestrator.ground.model.UnitLogs;
import com.ecosystems.orchestrator.ground.service.GroundStatusService;
import com.ecosystems.orchestrator.runner.model.RunnerCommand;
import com.ecosystems.orchestrator.runner.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runner.service.RunnersService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/grounds")
@RequiredArgsConstructor
public class UnitLogsController {

    private final RunnersService runners;
    private final GroundStatusService statusService;

    /** The legacy /containers path stays as an alias; the identifier is the ecosystem unit. */
    @GetMapping({"/{ground}/units/{unit}/logs", "/{ground}/containers/{unit}/logs"})
    public UnitLogs logs(@PathVariable String ground,
                         @PathVariable String unit,
                         @RequestParam(defaultValue = "250") int tail) {
        GroundStatus status = statusService.status(ground);
        ComponentStatus component = status.getComponents().stream()
                .filter(candidate -> unit.equals(candidate.getName()))
                .findFirst()
                .orElseThrow(() -> new UnitNotFoundException(
                        "unit \"" + unit + "\" not found in ecosystem " + ground));

        RunnerCommandResult result = runners.execute(RunnerCommand.logs(ground, unit, tail));
        if (!result.isSuccess() || result.getLogs() == null) {
            throw new IllegalStateException(result.getMessage());
        }
        UnitLogs raw = result.getLogs();
        raw.setStatus(component.getStatus());
        raw.setElapsed(component.getElapsed());
        raw.setUpIn(component.getUpIn());
        return raw;
    }
}
