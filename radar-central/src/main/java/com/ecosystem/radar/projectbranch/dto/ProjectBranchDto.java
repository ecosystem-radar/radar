/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.dto;

import java.time.Instant;

public record ProjectBranchDto(String id, String name, String kind, boolean writable,
                               String commitId, String commitMessage, String sourceBranch, String mergeRequest,
                               String mergeRequestUrl, String buildStatus, Boolean autoMerge, Instant createdAt,
                               Instant buildStartedAt, Instant buildFinishedAt, String pipelineUrl) {
}
