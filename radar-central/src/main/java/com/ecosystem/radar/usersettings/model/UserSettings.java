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
 * settings, while global layout preferences use ordinary columns.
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
    private boolean branchPinned;
    private int sidebarWidth = 236;
    private int planPanelHeight = 340;
    private boolean planPanelOpen;
    private boolean autoMergeMergeRequests;
    @NonNull
    private OffsetDateTime updatedAt;
}
