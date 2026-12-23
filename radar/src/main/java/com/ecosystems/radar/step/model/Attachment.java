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

package com.ecosystems.radar.step.model;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** One piece of evidence attached to a step result. */
@NoArgsConstructor
@Data
@AllArgsConstructor
public class Attachment {
    @NonNull
    private String uuid;
    @NonNull
    private String name;
    @NonNull
    private String type;
    @NonNull
    private String body;

    public static Attachment of(@NonNull String name, @NonNull String type, byte[] bytes) {
        return new Attachment(UUID.randomUUID().toString(), name, type,
                Base64.getEncoder().encodeToString(bytes));
    }

    public static Attachment text(@NonNull String name, @NonNull String type, @NonNull String content) {
        return of(name, type, content.getBytes(StandardCharsets.UTF_8));
    }
}
