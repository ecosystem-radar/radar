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
import com.radar.runner.testing.model.GroundSession;
import com.radar.runner.testing.model.GroundStartRequest;
import java.util.Map;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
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

    @PostMapping("/grounds/start")
    public Map<String, Object> start(@NonNull @RequestBody GroundStartRequest request) {
        GroundSession session = grounds.start(request.getBranchId(), request.getEcosystemId(),
                request.getVariables() == null ? Map.of() : request.getVariables());
        return Map.of("groundId", session.getId(), "ecosystemId", session.getEcosystem(), "network", session.getNetwork(),
                "status", "UP", "startedAt", session.getStartedAt().toString());
    }

    @PostMapping("/grounds/stop")
    public Map<String, Object> stop(@NonNull @RequestBody Map<String, String> body) {
        grounds.stop(body.get("groundId"));
        return Map.of("status", "STOPPED");
    }

    @PostMapping("/features/run")
    public JsonNode run(@NonNull @RequestBody Map<String, String> body) {
        GroundSession ground = grounds.require(body.get("groundId"));
        return tests.run(ground, body.get("branchId"), body.get("featureId"));
    }

}
