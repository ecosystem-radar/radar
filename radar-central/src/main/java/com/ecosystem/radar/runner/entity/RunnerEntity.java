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

package com.ecosystem.radar.runner.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Setter;
import org.springframework.lang.Nullable;

@Entity
@Table(name = "runners")
@Getter
@Setter
@NoArgsConstructor
public class RunnerEntity {

    @Id
    @NonNull
    private String id;

    @Column(nullable = false)
    @NonNull
    private String name;

    @Column(nullable = false)
    @NonNull
    private String type;

    @Column(nullable = false)
    @NonNull
    private String status;

    @Column(name = "default_runner", nullable = false)
    private boolean defaultRunner;

    @Column(name = "created_at", nullable = false)
    @NonNull
    private Instant createdAt;

    @Column(name = "attached_at")
    @Nullable
    private Instant attachedAt;

    @Column(name = "last_seen_at")
    @Nullable
    private Instant lastSeenAt;
}
