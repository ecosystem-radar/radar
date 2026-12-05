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

import com.ecosystems.orchestrator.ground.model.LifecycleActionResult;
import com.ecosystems.orchestrator.ground.service.GroundLifecycleService;
import com.ecosystems.orchestrator.ground.service.GroundStateService;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/grounds")
@RequiredArgsConstructor
public class GroundLifecycleController {

    private final GroundLifecycleService lifecycleService;
    private final GroundStateService groundStateService;
    private final ExecutorService startExecutor;

    @PostMapping("/{ground}/start")
    public ResponseEntity<?> start(@PathVariable String ground,
                                   @RequestParam(defaultValue = "false") boolean async) {
        if (async) {
            groundStateService.starting(ground);
            startExecutor.execute(() -> {
                try {
                    lifecycleService.start(ground);
                } catch (RuntimeException error) {
                    groundStateService.failed(ground, error.getMessage());
                }
            });
            return ResponseEntity.accepted().body(Map.of(
                    "ground", ground,
                    "action", "start",
                    "status", "starting",
                    "statusUrl", "/api/grounds/" + ground + "/status"));
        }
        return lifecycleResponse(ground, "start", lifecycleService.start(ground));
    }

    @PostMapping("/{ground}/stop")
    public ResponseEntity<?> stop(@PathVariable String ground) {
        return lifecycleResponse(ground, "stop", lifecycleService.stop(ground));
    }

    @PostMapping("/{ground}/attachTests")
    public ResponseEntity<?> attachTests(@PathVariable String ground) {
        lifecycleService.attachTests(ground);
        return ResponseEntity.ok(Map.of("ground", ground, "attached", true));
    }

    private ResponseEntity<?> lifecycleResponse(String ground, String action, LifecycleActionResult result) {
        if (result.getExitCode() == 0) {
            return ResponseEntity.ok(Map.of(
                    "ground", ground,
                    "action", action,
                    "exitCode", 0,
                    "output", result.getOutput()));
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "ground", ground,
                "action", action,
                "exitCode", result.getExitCode(),
                "output", result.getOutput()));
    }
}
