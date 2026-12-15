/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.featureplan.history.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;
import lombok.Data;

@Data
public class PlanExecutionHistoryDto {
    private UUID id;
    private String projectId;
    private String planPath;
    private String planName;
    private String status;
    private Instant startedAt;
    private Instant finishedAt;
    private Long durationMs;
    private JsonNode state;
}
