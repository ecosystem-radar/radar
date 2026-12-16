/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.projectbranch.dto;

import java.util.UUID;

public record ProjectBranchDto(UUID id, String name, boolean main) {
}
