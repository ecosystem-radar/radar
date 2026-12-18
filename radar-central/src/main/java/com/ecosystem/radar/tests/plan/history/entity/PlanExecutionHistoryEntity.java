/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.history.entity;

import org.springframework.lang.Nullable;
import lombok.NonNull;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "plan_execution_history")
@Getter
@Setter
@NoArgsConstructor
public class PlanExecutionHistoryEntity {

    @Id
    @NonNull
    private String id;

    @Column(name = "plan_id", nullable = false, length = 1024)
    @NonNull
    private String planId;

    @Column(name = "branch_id", nullable = false)
    @NonNull
    private String branchId;

    @Column(name = "plan_name", nullable = false, length = 255)
    @NonNull
    private String planName;

    @Column(nullable = false, length = 32)
    @NonNull
    private String status;

    @Column(name = "started_at", nullable = false)
    @NonNull
    private Instant startedAt;

    @Column(name = "finished_at")
    @Nullable
    private Instant finishedAt;

    @Column(name = "duration_ms")
    @Nullable
    private Long durationMs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    @NonNull
    private JsonNode state;

    @Column(name = "created_at", nullable = false)
    @NonNull
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    @NonNull
    private Instant updatedAt;
}
