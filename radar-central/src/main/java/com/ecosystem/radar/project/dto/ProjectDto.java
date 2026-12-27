/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystem.radar.project.dto;

import lombok.NoArgsConstructor;
import org.springframework.lang.Nullable;
import lombok.NonNull;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@NoArgsConstructor
@Data
public class ProjectDto {
    @NonNull
    private String id;
    @NotBlank
    @NonNull
    private String name;
    @Nullable
    private String description;
    @NonNull
    private String organizationId;
    @Nullable
    private String integrationType;
    @Nullable
    private String folderPath;
    @Nullable
    private String runnerId;
    private long ecosystems;
    private long plans;
    private long features;
    private long sizeBytes;
    private boolean canDelete;
}
