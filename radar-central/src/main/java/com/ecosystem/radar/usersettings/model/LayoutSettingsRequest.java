/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.lang.Nullable;

/** Partial update of global workspace layout preferences. */
@Data
@NoArgsConstructor
public class LayoutSettingsRequest {
    @Nullable
    private Boolean branchPinned;
    @Nullable
    private Integer sidebarWidth;
    @Nullable
    private Integer planPanelHeight;
    @Nullable
    private Boolean planPanelOpen;
}
