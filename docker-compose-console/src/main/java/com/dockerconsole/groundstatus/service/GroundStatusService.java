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

package com.dockerconsole.groundstatus.service;

import com.dockerconsole.groundstatus.model.ComponentStatus;
import com.dockerconsole.groundstatus.model.GroundStatus;
import com.dockerconsole.config.DockerConsoleProperties;
import com.dockerconsole.containerinspector.model.ContainerInfo;
import com.dockerconsole.containerinspector.service.DockerContainerInspectorService;
import com.dockerconsole.groundlifecycle.exceptions.GroundNotFoundException;
import com.dockerconsole.groundstate.model.GroundState;
import com.dockerconsole.groundstate.model.GroundStateSnapshot;
import com.dockerconsole.groundstate.service.GroundStateService;
import com.ecosystems.ecosystem.model.Ecosystem;
import com.ecosystems.ecosystem.service.EcosystemService;
import com.ecosystems.ground.model.UnitDockerComposeDefinition;
import com.ecosystems.units.model.EcosystemUnit;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Builds the live component table from ecosystem unit definitions. */
@Service
@RequiredArgsConstructor
public class GroundStatusService {

    private final EcosystemService ecosystemService;
    private final DockerContainerInspectorService inspector;
    private final GroundStateService groundStateService;
    private final DockerConsoleProperties properties;

    public GroundStatus status(String ecosystem) {
        Ecosystem ecosystemModel = ecosystemService.get(ecosystem);
        List<EcosystemUnit> units = List.copyOf(ecosystemModel.getUnits());
        GroundStateSnapshot snapshot = groundStateService.getSnapshot(ecosystem);
        Instant now = Instant.now();
        Instant startedAt = snapshot.getStartedAt();
        List<ComponentStatus> components = new ArrayList<>();

        for (EcosystemUnit unit : units) {
            UnitDockerComposeDefinition definition = unit.getUnitDefinition()
                    .getUnitDockerComposeDefinitionService()
                    .getUnitDockerComposeDefinition(ecosystem, unit, units);
            ContainerInfo info = inspector.inspect(definition.getContainer());
            String status = componentStatus(definition, info, snapshot.getState());
            Instant componentUpAt = "UP".equals(status)
                    ? groundStateService.recordComponentUp(ecosystem, definition.getName())
                    : groundStateService.componentUpAt(ecosystem, definition.getName());
            components.add(new ComponentStatus(
                    definition.getName(),
                    definition.getType(),
                    definition.getContainer(),
                    info == null ? "missing" : info.getState(),
                    info == null ? "none" : info.getHealth(),
                    info == null ? definition.getImage() : info.getImage(),
                    info == null ? "unknown" : info.getArchitecture(),
                    status,
                    formatElapsed(startedAt, now),
                    formatElapsed(startedAt, componentUpAt),
                    componentUpAt == null ? null : componentUpAt.toString()));
        }

        String overall = overall(components, snapshot.getState());
        Instant overallUpAt = snapshot.getUpAt();
        if (overallUpAt == null && "UP".equals(overall)) {
            overallUpAt = now;
        }
        return new GroundStatus(
                ecosystem,
                overall,
                now.toString(),
                startedAt == null ? null : startedAt.toString(),
                snapshot.getMessage(),
                formatElapsed(startedAt, now),
                formatElapsed(startedAt, overallUpAt),
                components,
                table(components));
    }

    private static String componentStatus(UnitDockerComposeDefinition definition,
                                          ContainerInfo info,
                                          GroundState trackerState) {
        if (trackerState == GroundState.FAILED) {
            return "FAILED";
        }
        boolean starting = trackerState == GroundState.STARTING;
        if (info == null) {
            return starting ? "PENDING" : "STOPPED";
        }
        return switch (info.getState()) {
            case "running" -> {
                if (!definition.isHealthchecked()) {
                    yield "UP";
                }
                yield switch (info.getHealth()) {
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

    /** ANSI color for terminal reports: green UP, yellow pending/starting, red failed. */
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
