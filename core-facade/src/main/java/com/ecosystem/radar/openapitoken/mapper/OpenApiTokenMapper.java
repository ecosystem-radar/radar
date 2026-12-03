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

package com.ecosystem.radar.openapitoken.mapper;

import com.ecosystem.radar.openapitoken.dto.OpenApiTokenDto;
import com.ecosystem.radar.openapitoken.entity.OpenApiTokenEntity;
import com.ecosystem.radar.openapitoken.model.OpenApiToken;
import com.ecosystem.radar.openapitoken.model.SaveOpenApiTokenRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface OpenApiTokenMapper {

    OpenApiTokenDto fromModelToDto(OpenApiToken token);

    @Mapping(target = "userId", source = "user.id")
    OpenApiToken fromEntityToModel(OpenApiTokenEntity entity);

    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    OpenApiToken fromSaveRequestToModel(SaveOpenApiTokenRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntityFromModel(OpenApiToken model, @MappingTarget OpenApiTokenEntity entity);
}
