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

package com.ecosystem.radar.projectintegration.mapper;

import com.ecosystem.radar.projectintegration.dto.ProjectIntegrationDto;
import com.ecosystem.radar.projectintegration.entity.ProjectIntegrationEntity;
import com.ecosystem.radar.projectintegration.model.CreateRequest;
import com.ecosystem.radar.projectintegration.model.ProjectIntegration;
import com.ecosystem.radar.projectintegration.model.UpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProjectIntegrationMapper {
    ProjectIntegrationDto fromModelToDto(ProjectIntegration integration);

    ProjectIntegration fromDtoToModel(ProjectIntegrationDto dto);

    ProjectIntegration fromCreateRequestToModel(CreateRequest request);

    ProjectIntegration fromUpdateRequestToModel(UpdateRequest request);

    @Mapping(target = "project", ignore = true)
    ProjectIntegrationEntity fromModelToEntity(ProjectIntegration integration);

    ProjectIntegration fromEntityToModel(ProjectIntegrationEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "project", ignore = true)
    void updateEntityFromModel(ProjectIntegration integration, @MappingTarget ProjectIntegrationEntity entity);
}
