/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.controller;

import org.springframework.lang.Nullable;

import lombok.NonNull;

import com.ecosystem.radar.projectbranch.dto.ProjectBranchDto;
import com.ecosystem.radar.projectbranch.service.ProjectBranchService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/branches")
@RequiredArgsConstructor
public class ProjectBranchController {

    private final ProjectBranchService service;

    @GetMapping
    public List<ProjectBranchDto> list(@PathVariable String projectId) {
        return service.list(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectBranchDto create(@PathVariable String projectId, @NonNull @RequestBody Map<String, Object> body) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
        boolean main = Boolean.parseBoolean(String.valueOf(body.getOrDefault("main", false)));
        return service.create(projectId, name, main);
    }

    @DeleteMapping("/{branchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String projectId, @PathVariable UUID branchId) {
        service.delete(projectId, branchId);
    }

    @PostMapping("/{branchId}/merge")
    public ProjectBranchDto merge(@PathVariable String projectId, @PathVariable UUID branchId,
                                  @RequestParam(required = false) @Nullable String targetBranchId) {
        return service.merge(projectId, branchId, targetBranchId);
    }

    @PostMapping("/{branchId}/main")
    public ProjectBranchDto markMain(@PathVariable String projectId, @PathVariable UUID branchId) {
        return service.markMain(projectId, branchId);
    }
}
