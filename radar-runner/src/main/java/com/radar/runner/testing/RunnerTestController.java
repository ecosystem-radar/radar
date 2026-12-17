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

package com.radar.runner.testing;

import com.fasterxml.jackson.databind.JsonNode;
import com.radar.runner.home.RunnerHome;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/runner")
@RequiredArgsConstructor
public class RunnerTestController {

    private final GroundSessionService grounds;
    private final FeatureTestContainerService tests;
    private final RunnerHome home;

    @PostMapping("/grounds/start")
    public Map<String, Object> start(@RequestBody Map<String, String> body) {
        GroundSessionService.GroundSession session = grounds.start(body.get("projectId"), body.get("branchId"), body.get("ecosystemId"));
        return Map.of("groundId", session.id(), "projectId", session.projectId(),
                "ecosystemId", session.ecosystem(), "network", session.network(),
                "status", "UP", "startedAt", session.startedAt().toString());
    }

    @PostMapping("/grounds/stop")
    public Map<String, Object> stop(@RequestBody Map<String, String> body) {
        grounds.stop(body.get("groundId"));
        return Map.of("status", "STOPPED");
    }

    @PostMapping("/features/run")
    public JsonNode run(@RequestBody Map<String, String> body) {
        GroundSessionService.GroundSession ground = grounds.require(body.get("groundId"));
        Path runRoot = home.getTempDirectory().resolve("features").resolve(UUID.randomUUID().toString());
        return tests.run(ground, body.get("projectId"), body.get("branchId"), body.get("featureId"), runRoot);
    }

    @GetMapping("/grounds/{id}")
    public Map<String, Object> status(@PathVariable String id) {
        GroundSessionService.GroundSession ground = grounds.active();
        if (ground == null || !ground.id().equals(id)) {
            return Map.of("status", "STOPPED");
        }
        return Map.of("groundId", ground.id(), "status", "UP", "ecosystem", ground.ecosystem());
    }
}
