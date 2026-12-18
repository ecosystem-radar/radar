/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.dto;

import com.ecosystem.radar.usersettings.model.FoldingSettings;
import lombok.Data;

@Data
public class UserSettingsDto {
    private FoldingSettings foldingSettings;
}
