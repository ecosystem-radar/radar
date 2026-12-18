/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.repository;

import lombok.NonNull;
import com.ecosystem.radar.usersettings.entity.UserSettingsEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSettingsRepository extends JpaRepository<UserSettingsEntity, String> {
    Optional<UserSettingsEntity> findByUser_Id(@NonNull String userId);
}
