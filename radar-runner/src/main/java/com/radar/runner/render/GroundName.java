/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.radar.runner.render;

/** Ground names are branch-scoped so equal ecosystems in different branches never overwrite each other. */
public final class GroundName {
    private GroundName() {
    }

    public static String of(String ecosystem, String branchId) {
        return branchId == null || branchId.isBlank() ? ecosystem : ecosystem + "-" + branchId;
    }
}
