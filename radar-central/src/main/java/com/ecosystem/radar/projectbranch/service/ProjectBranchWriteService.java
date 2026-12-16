/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.service;

import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.projectbranch.entity.ProjectBranchEntity;
import com.ecosystem.radar.projectbranch.repository.ProjectBranchRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystems.radar.project.ProjectBranchContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectBranchWriteService {

    private final ProjectBranchRepository branches;
    private final ProjectIntegrationRepository integrations;
    private final GitProjectService git;

    public ProjectBranchEntity currentBranch() {
        String value = ProjectBranchContext.require();
        UUID branchId;
        try {
            branchId = UUID.fromString(value);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid branchId");
        }
        return branches.findById(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
    }

    public ProjectBranchEntity requireWritable() {
        ProjectBranchEntity branch = currentBranch();
        ProjectEntity project = branch.getProject();
        if (project.getMainBranchId() != null && project.getMainBranchId().equals(branch.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The main branch is read-only; create a branch and merge it into main");
        }
        return branch;
    }

    public void syncCurrent(String message) {
        ProjectBranchEntity branch = currentBranch();
        ProjectEntity project = branch.getProject();
        if (project.getMainBranchId() != null && project.getMainBranchId().equals(branch.getId())) return;
        git.commitBranch(project.getId(), branch.getId(), message);
        ProjectIntegrationEntity integration = integrations.findByProject_Id(project.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
        if ("gitlab".equals(integration.getType())) {
            JsonNode parameters = integration.getIntegrationParameters();
            String url = text(parameters, "url");
            String token = text(parameters, "token");
            if (!url.isBlank()) {
                git.pushBranch(project.getId(), branch.getId(), branch.getName(), url, token);
            }
        }
    }

    private static String text(JsonNode node, String key) {
        if (node == null) return "";
        JsonNode value = node.get(key);
        return value != null && value.isTextual() ? value.asText() : "";
    }
}
