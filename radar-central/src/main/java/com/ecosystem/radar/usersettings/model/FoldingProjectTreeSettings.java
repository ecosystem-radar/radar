/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** Fold state for one project branch in the project tree. */
@Data
@NoArgsConstructor
public class FoldingProjectTreeSettings {

    /** Project-root-relative folder paths that are expanded. */
    @NonNull
    @JsonSetter(nulls = Nulls.SKIP)
    private List<String> expanded = new ArrayList<>();
}
