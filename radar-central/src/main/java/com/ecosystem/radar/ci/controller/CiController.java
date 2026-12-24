/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.ci.controller;

import com.ecosystem.radar.ci.dto.CiCommitBranchRequest;
import com.ecosystem.radar.ci.dto.CiCommitBranchResponse;
import com.ecosystem.radar.ci.dto.CiRefreshRequest;
import com.ecosystem.radar.ci.service.CiService;
import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import java.util.List;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ci")
@RequiredArgsConstructor
public class CiController {

    private final CiService service;

    @PostMapping("/refresh-main-branches")
    public List<ProjectBranchDto> refreshMainBranches(@NonNull @RequestBody CiRefreshRequest request) {
        return service.refreshMainBranches(request.getPlanId());
    }

    @PostMapping("/commit-branches")
    public CiCommitBranchResponse createCommitBranch(@NonNull @RequestBody CiCommitBranchRequest request) {
        return service.createCommitBranchAndRun(request);
    }
}
