/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.controller;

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
    public ProjectBranchDto create(@PathVariable String projectId, @RequestBody Map<String, String> body) {
        return service.create(projectId, body.get("name"));
    }

    @DeleteMapping("/{branchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String projectId, @PathVariable UUID branchId) {
        service.delete(projectId, branchId);
    }

    @PostMapping("/{branchId}/merge")
    public ProjectBranchDto merge(@PathVariable String projectId, @PathVariable UUID branchId) {
        return service.merge(projectId, branchId);
    }
}
