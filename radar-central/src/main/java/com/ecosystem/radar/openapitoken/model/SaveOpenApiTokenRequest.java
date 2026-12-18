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

package com.ecosystem.radar.openapitoken.model;

import org.springframework.lang.Nullable;
import lombok.NonNull;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@NoArgsConstructor
public class SaveOpenApiTokenRequest {
    @NotBlank
    @Size(max = 4096)
    @NonNull
    private String token;

    @NotBlank
    @Size(max = 1000)
    @NonNull
    private String baseUrl;

    @Size(max = 64)
    @Nullable
    private String providerType;

    @NotBlank
    @Size(max = 255)
    @NonNull
    private String model;

    private double temperature;
}
