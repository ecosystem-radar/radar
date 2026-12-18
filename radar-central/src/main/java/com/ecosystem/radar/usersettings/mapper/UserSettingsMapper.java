/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.mapper;

import com.ecosystem.radar.usersettings.dto.UserSettingsDto;
import com.ecosystem.radar.usersettings.entity.UserSettingsEntity;
import com.ecosystem.radar.usersettings.model.UserSettings;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface UserSettingsMapper {

    UserSettingsDto fromModelToDto(UserSettings settings);

    @Mapping(target = "userId", source = "user.id")
    UserSettings fromEntityToModel(UserSettingsEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntityFromModel(UserSettings model, @MappingTarget UserSettingsEntity entity);
}
