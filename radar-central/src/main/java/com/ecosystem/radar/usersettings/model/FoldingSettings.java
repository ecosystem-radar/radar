/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.model;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/**
 * Typed UI folding preferences. The project tree is keyed by project id and
 * then by branch id; each branch stores its expanded folder paths.
 */
@Data
@NoArgsConstructor
public class FoldingSettings {

    @NonNull
    @JsonSetter(nulls = Nulls.SKIP)
    private Map<String, Map<String, FoldingProjectTreeSettings>> projectTree = new LinkedHashMap<>();
}
