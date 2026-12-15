/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystem.radar.project.service;

import com.ecosystem.radar.project.config.ProjectsProperties;
import com.ecosystem.radar.project.dto.ProjectSettingsDto;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.git.GitProjectService;
import com.ecosystem.radar.project.model.UpdateProjectSettingsRequest;
import com.ecosystem.radar.project.repository.ProjectRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectSettingsService {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._ -]+");

    private final ProjectRepository projectRepository;
    private final ProjectIntegrationRepository integrationRepository;
    private final ProjectsProperties properties;
    private final GitProjectService gitProjectService;

    @Transactional(readOnly = true)
    public ProjectSettingsDto get(String projectId) {
        ProjectEntity project = project(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        ObjectNode parameters = gitProjectService.parameters(integration);
        ProjectSettingsDto dto = new ProjectSettingsDto();
        dto.setId(project.getId());
        dto.setName(project.getName());
        dto.setIntegrationType(integration.getType());
        dto.setFolderPath(text(parameters.get("path")));
        dto.setExternalId(text(parameters.get("id")));
        dto.setGitUrl(text(parameters.get("url")));
        dto.setHasToken(!text(parameters.get("token")).isBlank());
        dto.setBranch(text(parameters.get("branch")));
        dto.setRadarPath(text(parameters.get("radarPath")));
        dto.setWebhookUrl("/api/projects/" + projectId + "/git-webhook");
        dto.setHasWebhookSecret(!text(parameters.get("webhookSecret")).isBlank());
        dto.setCheckoutState(text(parameters.get("checkoutState")));
        dto.setCheckoutError(text(parameters.get("checkoutError")));
        dto.setLastCheckoutAt(text(parameters.get("lastCheckoutAt")));
        return dto;
    }

    public ProjectSettingsDto update(String projectId, UpdateProjectSettingsRequest request) {
        ProjectEntity project = project(projectId);
        ProjectIntegrationEntity integration = integration(projectId);
        ObjectNode parameters = gitProjectService.parameters(integration);
        String oldName = project.getName();
        String name = request.getName() == null || request.getName().isBlank()
                ? oldName : request.getName().trim();
        if (!name.equals(oldName)) {
            if (!NAME.matcher(name).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid project name");
            }
            projectRepository.findByOrganization_IdAndName(project.getOrganizationId(), name)
                    .filter(other -> !other.getId().equals(projectId))
                    .ifPresent(other -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "A project with this name already exists");
                    });
            renameLink(oldName, name, parameters);
            project.setName(name);
            integration.setName(name);
        }
        if ("git".equals(integration.getType())) {
            if (request.getGitUrl() != null && !request.getGitUrl().isBlank()) {
                parameters.put("url", request.getGitUrl().trim());
            }
            if (request.getToken() != null && !request.getToken().isBlank()) {
                parameters.put("token", request.getToken().trim());
            }
            if (request.getBranch() != null && !request.getBranch().isBlank()) {
                parameters.put("branch", request.getBranch().trim());
            }
            if (request.getRadarPath() != null && !request.getRadarPath().isBlank()) {
                parameters.put("radarPath", request.getRadarPath().trim());
            }
            if (request.getWebhookSecret() != null && !request.getWebhookSecret().isBlank()) {
                parameters.put("webhookSecret", request.getWebhookSecret().trim());
            }
        }
        projectRepository.save(project);
        integrationRepository.save(integration);
        return get(projectId);
    }

    public ProjectSettingsDto checkout(String projectId) {
        ProjectIntegrationEntity integration = integration(projectId);
        if (!"git".equals(integration.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Checkout is only available for Git projects");
        }
        ObjectNode parameters = gitProjectService.parameters(integration);
        parameters.put("checkoutState", "CHECKING_OUT");
        parameters.remove("checkoutError");
        integrationRepository.save(integration);
        gitProjectService.refreshAsync(projectId);
        return get(projectId);
    }

    private void renameLink(String oldName, String newName, ObjectNode parameters) {
        Path root = Path.of(properties.getDirectory()).toAbsolutePath().normalize();
        Path oldLink = root.resolve(oldName);
        Path newLink = root.resolve(newName);
        if (Files.exists(newLink, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Project folder already exists");
        }
        Path target = null;
        if (Files.isSymbolicLink(oldLink)) {
            try {
                target = Files.readSymbolicLink(oldLink);
            } catch (IOException error) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot read project link", error);
            }
        }
        try {
            if (Files.isSymbolicLink(oldLink)) Files.delete(oldLink);
            if (target != null) Files.createSymbolicLink(newLink, target);
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot rename project link", error);
        }
        parameters.put("link", newLink.toString());
    }

    private ProjectEntity project(String id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    private ProjectIntegrationEntity integration(String id) {
        return integrationRepository.findByProject_Id(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
    }

    private String text(JsonNode node) {
        return node == null || !node.isTextual() ? "" : node.asText();
    }
}
