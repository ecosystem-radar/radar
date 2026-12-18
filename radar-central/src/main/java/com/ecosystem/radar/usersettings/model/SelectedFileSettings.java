/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** The last project file selected by the user for each project and branch. */
@Data
@NoArgsConstructor
public class SelectedFileSettings {

    /** project id -> branch id -> project-relative file path */
    @NonNull
    private Map<String, Map<String, String>> projectFiles = new LinkedHashMap<>();
}
