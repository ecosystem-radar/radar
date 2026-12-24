/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.dto;

public record ProjectBranchDto(String id, String name, String kind, boolean writable,
                               String commitId, String sourceBranch, String mergeRequest,
                               String mergeRequestUrl, String buildStatus) {
}
