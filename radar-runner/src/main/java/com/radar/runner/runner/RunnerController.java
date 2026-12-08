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

package com.radar.runner.runner;

import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.model.RunnerHealth;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/runner")
@RequiredArgsConstructor
public class RunnerController {

    private final LocalDockerRunnerService runnerService;

    @PostMapping("/commands")
    public RunnerCommandResult execute(@RequestBody RunnerCommand command) {
        return runnerService.execute(runnerService.runner(), command);
    }

    @GetMapping("/health")
    public RunnerHealth health() {
        return runnerService.health(runnerService.runner());
    }
}
