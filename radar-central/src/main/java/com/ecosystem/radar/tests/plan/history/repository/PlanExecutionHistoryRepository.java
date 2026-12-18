/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.tests.plan.history.repository;

import com.ecosystem.radar.tests.plan.history.entity.PlanExecutionHistoryEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlanExecutionHistoryRepository extends JpaRepository<PlanExecutionHistoryEntity, String> {

    List<PlanExecutionHistoryEntity> findByPlanIdStartingWithAndBranchIdOrderByStartedAtDesc(String planIdPrefix,
                                                                                              String branchId);

    List<PlanExecutionHistoryEntity> findByStatusIn(Collection<String> statuses);

    List<PlanExecutionHistoryEntity> findByPlanIdAndBranchIdAndStatusIn(String planId, String branchId,
                                                                         Collection<String> statuses);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PlanExecutionHistoryEntity history where history.planId = :planId and history.branchId = :branchId")
    int deleteByPlanIdAndBranchId(@Param("planId") String planId, @Param("branchId") String branchId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from PlanExecutionHistoryEntity history
            where (history.planId like '%/tmp/%' or history.planId like '%-tmp-plan.yaml')
              and history.planId <> :planId
              and history.branchId = :branchId
              and history.status in ('PASSED', 'FAILED', 'STOPPED')
            """)
    int deleteTemporaryExcept(@Param("planId") String planId, @Param("branchId") String branchId);
}
