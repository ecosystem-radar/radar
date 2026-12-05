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

package com.ecosystems.orchestrator.runners.controller;

import com.ecosystems.orchestrator.runners.model.Runner;
import com.ecosystems.orchestrator.runners.model.RunnerHealth;
import com.ecosystems.orchestrator.runners.model.RunnerRegistrationRequest;
import com.ecosystems.orchestrator.runners.service.RunnersRegistry;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runners")
@RequiredArgsConstructor
public class RunnerController {

    private final RunnersRegistry registry;

    @GetMapping
    public List<Runner> list() {
        return registry.runners();
    }

    @PostMapping("/register")
    public Runner register(@RequestBody RunnerRegistrationRequest runner) {
        return registry.register(runner);
    }

    @GetMapping("/{id}/health")
    public RunnerHealth health(@PathVariable String id) {
        return registry.health(id);
    }

    @PostMapping("/{id}/poll")
    public Runner poll(@PathVariable String id) {
        return registry.poll(id);
    }

    @PostMapping("/{id}/heartbeat")
    public Runner heartbeat(@PathVariable String id, @RequestBody RunnerHealth health) {
        return registry.heartbeat(id, health);
    }
}
