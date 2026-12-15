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
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.repository.ProjectRepository;
import com.ecosystem.radar.projectdraft.repository.ProjectDraftRepository;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import com.ecosystems.radar.ProjectDirectoryResolver;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Resolves the logical project id in a path to the project's stored workspace directory. */
@Component
@RequiredArgsConstructor
public class DatabaseProjectDirectoryResolver implements ProjectDirectoryResolver, com.ecosystems.ecosystem.ProjectDirectoryResolver {

    private final ProjectRepository projects;
    private final ProjectIntegrationRepository integrations;
    private final ProjectDraftRepository drafts;
    private final ProjectsProperties properties;

    @Override
    public List<String> projectIds() {
        return projects.findAll().stream().map(ProjectEntity::getId).toList();
    }

    @Override
    public Optional<Path> projectRoot(String projectId) {
        Optional<ProjectEntity> project = projects.findById(projectId);
        if (project.isPresent()) {
            return integrations.findByProject_Id(projectId)
                    .map(integration -> integration.getIntegrationParameters() == null
                            ? null : integration.getIntegrationParameters().get("path"))
                    .filter(path -> path != null && path.isTextual())
                    .map(JsonNode::asText)
                    .map(this::resolveDirectory);
        }
        // Legacy draft addressing by its folder id.
        return drafts.findByFolder(projectId).flatMap(draft -> projectRoot(draft.getProject().getId())
                .map(root -> root.resolve(draft.getFolder()).normalize()));
    }

    private Path resolveDirectory(String configured) {
        Path path = Path.of(configured);
        if (path.isAbsolute()) return path.normalize();
        return projectsRoot().resolve(configured).normalize();
    }

    private Path projectsRoot() {
        return Path.of(properties.getDirectory()).toAbsolutePath().normalize();
    }
}
