/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.dto;

import com.ecosystem.radar.usersettings.model.FoldingSettings;
import com.ecosystem.radar.usersettings.model.SelectedFileSettings;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

@Data
@NoArgsConstructor
public class UserSettingsDto {
    @NonNull
    private FoldingSettings foldingSettings;
    @NonNull
    private SelectedFileSettings selectedFiles;
}
