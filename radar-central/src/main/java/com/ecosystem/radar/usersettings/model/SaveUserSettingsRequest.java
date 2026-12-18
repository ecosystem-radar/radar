/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SaveUserSettingsRequest {
    @NotNull
    private FoldingSettings foldingSettings;
}
