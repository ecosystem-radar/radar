/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.dto;

import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import com.ecosystem.radar.tests.plan.history.dto.PlanExecutionHistoryDto;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CiCommitBranchResponse {
    private ProjectBranchDto branch;
    private PlanExecutionHistoryDto run;
}
