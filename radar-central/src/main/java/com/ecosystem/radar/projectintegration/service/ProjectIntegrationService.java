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

package com.ecosystem.radar.projectintegration.service;

import lombok.NonNull;

import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.repository.ProjectEntityRepository;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.mapper.ProjectIntegrationMapper;
import com.ecosystem.radar.projectintegration.model.CreateRequest;
import com.ecosystem.radar.projectintegration.model.ProjectIntegration;
import com.ecosystem.radar.projectintegration.model.UpdateRequest;
import com.ecosystem.radar.projectintegration.repository.ProjectIntegrationRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectIntegrationService {

    private final ProjectIntegrationRepository repository;
    private final ProjectEntityRepository projectRepository;
    private final ProjectIntegrationMapper mapper;

    @Transactional(readOnly = true)
    public List<ProjectIntegration> findAll() {
        return repository.findAll().stream().map(mapper::fromEntityToModel).toList();
    }

    @Transactional(readOnly = true)
    public ProjectIntegration findById(@NonNull String id) {
        return mapper.fromEntityToModel(findEntity(id));
    }

    public ProjectIntegration create(@NonNull CreateRequest request) {
        validateType(request.getType());
        ProjectIntegration integration = mapper.fromCreateRequestToModel(request);
        ProjectIntegrationEntity entity = mapper.fromModelToEntity(integration);
        entity.setProject(findProject(request.getProjectId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public ProjectIntegration update(@NonNull String id, @NonNull UpdateRequest request) {
        validateType(request.getType());
        ProjectIntegrationEntity entity = findEntity(id);
        ProjectIntegration incoming = mapper.fromUpdateRequestToModel(request);
        mapper.updateEntityFromModel(incoming, entity);
        entity.setProject(findProject(request.getProjectId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public void delete(@NonNull String id) {
        repository.delete(findEntity(id));
    }

    private void validateType(String type) {
        if (type != null && !type.isBlank() && !"local".equals(type) && !"gitlab".equals(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Integration type must be local or gitlab");
        }
    }

    private ProjectIntegrationEntity findEntity(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project integration not found"));
    }

    private ProjectEntity findProject(String id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }
}
