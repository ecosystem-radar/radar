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

package com.ecosystem.radar.project.mapper;

import com.ecosystem.radar.project.dto.ProjectDto;
import com.ecosystem.radar.project.entity.ProjectEntity;
import com.ecosystem.radar.project.model.AttachLocalProjectRequest;
import com.ecosystem.radar.project.model.CreateLocalProjectRequest;
import com.ecosystem.radar.project.model.CreateRequest;
import com.ecosystem.radar.project.model.Project;
import com.ecosystem.radar.project.model.UpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface ProjectMapper {
    ProjectDto fromModelToDto(Project project);

    Project fromDtoToModel(ProjectDto dto);

    @Mapping(target = "id", ignore = true)
    Project fromCreateRequestToModel(CreateRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "organizationId", ignore = true)
    @Mapping(target = "ecosystems", ignore = true)
    @Mapping(target = "plans", ignore = true)
    @Mapping(target = "features", ignore = true)
    Project fromCreateLocalRequestToModel(CreateLocalProjectRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "organizationId", ignore = true)
    @Mapping(target = "ecosystems", ignore = true)
    @Mapping(target = "plans", ignore = true)
    @Mapping(target = "features", ignore = true)
    Project fromAttachLocalRequestToModel(AttachLocalProjectRequest request);

    @Mapping(target = "id", ignore = true)
    Project fromUpdateRequestToModel(UpdateRequest request);

    @Mapping(target = "organization", ignore = true)
    ProjectEntity fromModelToEntity(Project project);

    Project fromEntityToModel(ProjectEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "organization", ignore = true)
    void updateEntityFromModel(Project project, @MappingTarget ProjectEntity entity);
}
