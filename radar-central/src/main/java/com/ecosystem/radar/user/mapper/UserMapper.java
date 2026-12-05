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

package com.ecosystem.radar.user.mapper;

import com.ecosystem.radar.user.dto.UserDto;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.model.CreateRequest;
import com.ecosystem.radar.user.model.UpdateRequest;
import com.ecosystem.radar.user.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface UserMapper {
    UserDto fromModelToDto(User user);

    User fromDtoToModel(UserDto dto);

    @Mapping(target = "id", ignore = true)
    User fromCreateRequestToModel(CreateRequest request);

    @Mapping(target = "id", ignore = true)
    User fromUpdateRequestToModel(UpdateRequest request);

    @Mapping(target = "organization", ignore = true)
    UserEntity fromModelToEntity(User user);

    User fromEntityToModel(UserEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "organization", ignore = true)
    @Mapping(target = "defaultProject", ignore = true)
    void updateEntityFromModel(User user, @MappingTarget UserEntity entity);
}
