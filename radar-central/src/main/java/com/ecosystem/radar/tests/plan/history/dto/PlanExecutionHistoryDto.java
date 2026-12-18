/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.history.dto;

import lombok.NoArgsConstructor;
import org.springframework.lang.Nullable;
import lombok.NonNull;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import lombok.Data;

@NoArgsConstructor
@Data
public class PlanExecutionHistoryDto {
    @NonNull
    private String id;
    @NonNull
    private String planId;
    @NonNull
    private String branchId;
    @NonNull
    private String planName;
    @NonNull
    private String status;
    @NonNull
    private Instant startedAt;
    @Nullable
    private Instant finishedAt;
    @Nullable
    private Long durationMs;
    @NonNull
    private JsonNode state;
}
