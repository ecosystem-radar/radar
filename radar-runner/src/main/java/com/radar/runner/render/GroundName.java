/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.radar.runner.render;

import lombok.NonNull;

/** Ground names are branch-scoped so equal ecosystems in different branches never overwrite each other. */
public final class GroundName {
    private GroundName() {
    }

    public static String of(@NonNull String ecosystem, @NonNull String branchId) {
        return ecosystem + "-" + branchId;
    }
}
