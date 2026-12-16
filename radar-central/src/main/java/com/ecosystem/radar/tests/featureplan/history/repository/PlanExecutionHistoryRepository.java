/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.featureplan.history.repository;

import com.ecosystem.radar.tests.featureplan.history.entity.PlanExecutionHistoryEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlanExecutionHistoryRepository extends JpaRepository<PlanExecutionHistoryEntity, UUID> {

    List<PlanExecutionHistoryEntity> findByPlanIdStartingWithAndBranchIdOrderByStartedAtDesc(String planIdPrefix, UUID branchId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO plan_execution_history
                (id, plan_id, branch_id, plan_name, status, started_at, finished_at, duration_ms, state, run_id, created_at, updated_at)
            VALUES
                (:id, :planId, :branchId, :planName, :status, :startedAt, :finishedAt, :durationMs,
                 CAST(:state AS jsonb), :runId, :now, :now)
            ON CONFLICT (plan_id, branch_id) DO UPDATE SET
                plan_name = EXCLUDED.plan_name,
                status = EXCLUDED.status,
                started_at = EXCLUDED.started_at,
                finished_at = EXCLUDED.finished_at,
                duration_ms = EXCLUDED.duration_ms,
                state = EXCLUDED.state,
                run_id = EXCLUDED.run_id,
                updated_at = EXCLUDED.updated_at
            WHERE plan_execution_history.run_id IS DISTINCT FROM EXCLUDED.run_id
               OR plan_execution_history.run_id = EXCLUDED.run_id
            """, nativeQuery = true)
    void upsert(@Param("id") UUID id, @Param("planId") String planId,
                @Param("branchId") UUID branchId, @Param("planName") String planName,
                @Param("status") String status, @Param("startedAt") Instant startedAt,
                @Param("finishedAt") Instant finishedAt, @Param("durationMs") Long durationMs,
                @Param("state") String state, @Param("runId") String runId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from PlanExecutionHistoryEntity history
            where (history.planId like '%/tmp/%' or history.planId like '%-tmp-plan.yaml')
              and history.planId <> :planId
              and history.branchId = :branchId
            """)
    int deleteTemporaryExcept(@Param("planId") String planId, @Param("branchId") UUID branchId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE plan_execution_history
            SET status = :status,
                started_at = :startedAt,
                finished_at = :finishedAt,
                duration_ms = :durationMs,
                state = CAST(:state AS jsonb),
                updated_at = :now
            WHERE plan_id = :planId AND branch_id = :branchId AND run_id = :runId
            """, nativeQuery = true)
    int updateForRun(@Param("planId") String planId, @Param("branchId") UUID branchId, @Param("runId") String runId,
                     @Param("status") String status, @Param("startedAt") Instant startedAt,
                     @Param("finishedAt") Instant finishedAt, @Param("durationMs") Long durationMs,
                     @Param("state") String state, @Param("now") Instant now);
}
