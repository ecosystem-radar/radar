/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.lang.Nullable;

@Data
@NoArgsConstructor
public class SaveUserSettingsRequest {
    @NonNull
    @NotNull
    private FoldingSettings foldingSettings;
    @NonNull
    @NotNull
    private SelectedFileSettings selectedFiles;
    @Nullable
    private Boolean branchPinned;
    @Nullable
    private Integer sidebarWidth;
    @Nullable
    private Integer planPanelHeight;
    @Nullable
    private Boolean planPanelOpen;
    @Nullable
    private Boolean autoMergeMergeRequests;
}
