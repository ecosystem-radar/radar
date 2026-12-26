/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.lang.Nullable;

@Data
@NoArgsConstructor
public class CiCommitBranchRequest {
    @NonNull
    private String planId;
    @NonNull
    @JsonAlias("commit")
    private String commitId;
    @NonNull
    @JsonAlias("branch")
    private String sourceBranch;
    @Nullable
    private String mergeRequest;
    @NonNull
    private Map<String, String> variables = new LinkedHashMap<>();
}
