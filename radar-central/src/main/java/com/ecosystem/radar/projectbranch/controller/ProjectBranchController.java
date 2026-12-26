/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.controller;

import org.springframework.lang.Nullable;

import lombok.NonNull;

import com.ecosystem.radar.auth.service.AuthService;
import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/branches")
@RequiredArgsConstructor
public class ProjectBranchController {

    private final ProjectBranchService service;
    private final AuthService authService;

    @GetMapping
    public List<ProjectBranchDto> list(@NonNull @PathVariable String projectId) {
        return service.list(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectBranchDto create(@NonNull @PathVariable String projectId, @NonNull @RequestBody Map<String, Object> body,
                                   @CookieValue(value = "radar_user", required = false) @Nullable String cookie) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
        Boolean autoMerge = body.get("autoMerge") instanceof Boolean value ? value : null;
        return service.create(projectId, name, autoMerge, authService.optionalUserId(cookie));
    }

    @PatchMapping("/{branchId}")
    public ProjectBranchDto updateAutoMerge(@NonNull @PathVariable String projectId,
                                             @NonNull @PathVariable String branchId,
                                             @NonNull @RequestBody Map<String, Object> body) {
        Boolean autoMerge = body.get("autoMerge") instanceof Boolean value ? value : null;
        if (autoMerge == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "autoMerge is required");
        }
        return service.updateAutoMerge(projectId, branchId, autoMerge);
    }

    @DeleteMapping("/{branchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@NonNull @PathVariable String projectId, @NonNull @PathVariable String branchId) {
        service.delete(projectId, branchId);
    }

    @PostMapping("/{branchId}/pull")
    public ProjectBranchDto pull(@NonNull @PathVariable String projectId, @NonNull @PathVariable String branchId) {
        return service.pull(projectId, branchId);
    }

    @PostMapping("/{branchId}/push")
    public ProjectBranchDto push(@NonNull @PathVariable String projectId, @NonNull @PathVariable String branchId) {
        return service.push(projectId, branchId);
    }

    @PostMapping("/{branchId}/merge")
    public ProjectBranchDto merge(@NonNull @PathVariable String projectId, @NonNull @PathVariable String branchId,
                                  @RequestParam(required = false) @Nullable String targetBranchId) {
        return service.merge(projectId, branchId, targetBranchId);
    }

}
