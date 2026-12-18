/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import java.time.OffsetDateTime;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Per-user personalization. Each personalization concern has its own typed
 * field; JSONB stores the project/branch nested folding and selected-file
 * settings.
 */
@Data
@NoArgsConstructor
public class UserSettings {
    @NonNull
    private String userId;
    @NonNull
    private FoldingSettings foldingSettings;
    @NonNull
    private SelectedFileSettings selectedFiles;
    @NonNull
    private OffsetDateTime updatedAt;
}
