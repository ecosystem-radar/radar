/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystems.radar.project;

/** Carries the branch id of the current project operation into the shared filesystem repository. */
public final class ProjectBranchContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private ProjectBranchContext() {
    }

    public static void set(String branchId) {
        CURRENT.set(branchId == null || branchId.isBlank() ? null : branchId.trim());
    }

    public static String get() {
        return CURRENT.get();
    }

    public static String require() {
        String branchId = CURRENT.get();
        if (branchId == null || branchId.isBlank()) {
            throw new IllegalArgumentException("branchId is required");
        }
        return branchId;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
