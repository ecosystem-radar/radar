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

package com.ecosystem.radar.editortheme.entity;

import org.springframework.lang.Nullable;
import lombok.NonNull;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "editor_language")
@Getter
@Setter
@NoArgsConstructor
public class EditorLanguageEntity {
    @Id
    @NonNull
    private String id;

    @Column(nullable = false)
    @NonNull
    private String name;

    @Column(nullable = false)
    @Nullable
    private String extensions;

    @Column(name = "tokenizer_key", nullable = false)
    @NonNull
    private String tokenizerKey;

    @Column(nullable = false)
    private boolean builtin;
}
