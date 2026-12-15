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

    @PostMapping("/start")
    public ResponseEntity<?> start(@RequestParam String ecosystemId,
                                   @RequestParam(defaultValue = "false") boolean async) {
        if (async) {
            groundStateService.starting(ecosystemId);
            startExecutor.execute(() -> {
                try {
                    lifecycleService.start(ecosystemId);
                } catch (RuntimeException error) {
                    groundStateService.failed(ecosystemId, error.getMessage());
                }
            });
            return ResponseEntity.accepted().body(Map.of(
                    "ecosystemId", ecosystemId,
                    "action", "start",
                    "status", "starting",
                    "statusUrl", "/api/grounds/status?ecosystemId=" + ecosystemId));
        }
        return lifecycleResponse(ecosystemId, "start", lifecycleService.start(ecosystemId));
    }

    @PostMapping("/stop")
    public ResponseEntity<?> stop(@RequestParam String ecosystemId) {
        return lifecycleResponse(ecosystemId, "stop", lifecycleService.stop(ecosystemId));
    }

    @PostMapping("/attachTests")
    public ResponseEntity<?> attachTests(@RequestParam String ecosystemId) {
        lifecycleService.attachTests(ecosystemId);
        return ResponseEntity.ok(Map.of("ecosystemId", ecosystemId, "attached", true));
    }

    private ResponseEntity<?> lifecycleResponse(String ecosystemId, String action, LifecycleActionResult result) {
        if (result.getExitCode() == 0) {
            return ResponseEntity.ok(Map.of(
                    "ecosystemId", ecosystemId,
                    "action", action,
                    "exitCode", 0,
                    "output", result.getOutput()));
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "ecosystemId", ecosystemId,
                "action", action,
                "exitCode", result.getExitCode(),
                "output", result.getOutput()));
    }
}
