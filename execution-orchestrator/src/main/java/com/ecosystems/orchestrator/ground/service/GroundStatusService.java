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

package com.ecosystems.orchestrator.ground.service;

import com.ecosystems.orchestrator.ground.model.ComponentStatus;
import com.ecosystems.orchestrator.ground.model.GroundState;
import com.ecosystems.orchestrator.ground.model.GroundStateSnapshot;
import com.ecosystems.orchestrator.ground.model.GroundStatus;
import com.ecosystems.orchestrator.runners.model.RunnerCommand;
import com.ecosystems.orchestrator.runners.model.RunnerCommandResult;
import com.ecosystems.orchestrator.runners.model.RunnerComponent;
import com.ecosystems.orchestrator.runners.service.RunnersRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GroundStatusService {

    private final RunnersRegistry runners;
    private final GroundStateService state;

    public GroundStatus status(String ecosystem) {
        GroundStateSnapshot snapshot = state.getSnapshot(ecosystem);
        RunnerCommandResult result = runners.execute(RunnerCommand.status(ecosystem));
        if (!result.isSuccess() || result.getGroundStatus() == null) {
            GroundStatus last = state.lastStatus(ecosystem);
            if (last != null) {
                return last;
            }
            throw new IllegalStateException("cannot read ground status for " + ecosystem
                    + ": " + result.getMessage());
        }

        List<RunnerComponent> rawComponents = result.getGroundStatus().getComponents() == null
                ? List.of()
                : result.getGroundStatus().getComponents();
        Instant now = Instant.now();
        Instant startedAt = snapshot.getStartedAt();
        List<ComponentStatus> components = new ArrayList<>();
        for (RunnerComponent component : rawComponents) {
            String status = componentStatus(component, snapshot.getState());
            Instant upAt = "UP".equals(status)
                    ? state.recordComponentUp(ecosystem, component.getName())
                    : state.componentUpAt(ecosystem, component.getName());
            components.add(new ComponentStatus(
                    component.getName(),
                    component.getKind(),
                    component.getRuntimeId(),
                    component.getState(),
                    component.getHealth(),
                    component.getImage(),
                    component.getArchitecture(),
                    status,
                    formatElapsed(startedAt, now),
                    formatElapsed(startedAt, upAt),
                    upAt == null ? null : upAt.toString()));
        }

        String overall = overall(components, snapshot.getState());
        Instant overallUpAt = snapshot.getUpAt();
        if (overallUpAt == null && "UP".equals(overall)) {
            overallUpAt = now;
        }
        GroundStatus ground = new GroundStatus(
                ecosystem,
                overall,
                now.toString(),
                startedAt == null ? null : startedAt.toString(),
                snapshot.getMessage(),
                formatElapsed(startedAt, now),
                formatElapsed(startedAt, overallUpAt),
                List.copyOf(components),
                table(components));
        state.updateStatus(ecosystem, ground);
        return ground;
    }

    private static String componentStatus(RunnerComponent component, GroundState trackerState) {
        if (trackerState == GroundState.FAILED) {
            return "FAILED";
        }
        boolean starting = trackerState == GroundState.STARTING;
        if (component == null) {
            return starting ? "PENDING" : "STOPPED";
        }
        String state = component.getState();
        if (state == null) {
            return starting ? "PENDING" : "STOPPED";
        }
        return switch (state) {
            case "running" -> {
                if (!component.isHealthchecked()) {
                    yield "UP";
                }
                yield switch (component.getHealth()) {
                    case "healthy" -> "UP";
                    case "unhealthy" -> starting ? "STARTING" : "FAILED";
                    default -> "STARTING";
                };
            }
            case "restarting" -> starting ? "STARTING" : "FAILED";
            case "created" -> starting ? "PENDING" : "STOPPED";
            case "exited", "dead" -> starting ? "STARTING" : "STOPPED";
            default -> starting ? "PENDING" : "STOPPED";
        };
    }

    private static String overall(List<ComponentStatus> components, GroundState trackerState) {
        if (trackerState == GroundState.STOPPING) {
            return "STOPPING";
        }
        if (trackerState == GroundState.FAILED) {
            return "FAILED";
        }
        boolean allUp = !components.isEmpty()
                && components.stream().allMatch(component -> "UP".equals(component.getStatus()));
        if (allUp) {
            return "UP";
        }
        boolean progress = components.stream()
                .anyMatch(component -> "STARTING".equals(component.getStatus())
                        || "PENDING".equals(component.getStatus()));
        if (progress || trackerState == GroundState.STARTING) {
            return "STARTING";
        }
        if (components.stream().anyMatch(component -> "FAILED".equals(component.getStatus()))) {
            return "FAILED";
        }
        return "STOPPED";
    }

    private static String table(List<ComponentStatus> components) {
        StringBuilder text = new StringBuilder();
        text.append(String.format("%-32s %-24s %-10s %-10s %-10s %-9s %-9s%n",
                "COMPONENT", "TYPE", "STATE", "HEALTH", "STATUS", "ELAPSED", "UP IN"));
        for (ComponentStatus component : components) {
            String paddedStatus = String.format("%-10s", component.getStatus());
            text.append(String.format("%-32s %-24s %-10s %-10s %s %-9s %-9s%n",
                    component.getName(),
                    component.getKind(),
                    component.getState(),
                    component.getHealth(),
                    colorize(component.getStatus(), paddedStatus),
                    component.getElapsed(),
                    component.getUpIn()));
        }
        return text.toString();
    }

    private static String formatElapsed(Instant from, Instant to) {
        if (from == null || to == null) {
            return "-";
        }
        long seconds = Math.max(0, Duration.between(from, to).getSeconds());
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long remaining = seconds % 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m " + remaining + "s";
        }
        if (minutes > 0) {
            return minutes + "m " + remaining + "s";
        }
        return remaining + "s";
    }

    public static String colorize(String status, String text) {
        return switch (status) {
            case "UP" -> "\u001b[32m" + text + "\u001b[0m";
            case "STARTING", "PENDING" -> "\u001b[33m" + text + "\u001b[0m";
            case "FAILED" -> "\u001b[31m" + text + "\u001b[0m";
            case "STOPPED" -> "\u001b[90m" + text + "\u001b[0m";
            default -> text;
        };
    }
}
