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

package com.ecosystem.radar.openapitoken.entity;

import lombok.NonNull;
import com.ecosystem.radar.user.entity.UserEntity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "openapi_tokens")
@Getter
@Setter
@NoArgsConstructor
public class OpenApiTokenEntity {

    @Id
    @NonNull
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @NonNull
    private UserEntity user;

    @Column(nullable = false, columnDefinition = "text")
    @NonNull
    private String token;

    @Column(name = "base_url", nullable = false, length = 1000)
    @NonNull
    private String baseUrl;

    @Column(name = "provider_type", nullable = false, length = 64)
    @NonNull
    private String providerType;

    @Column(nullable = false, length = 255)
    @NonNull
    private String model;

    @Column(nullable = false)
    private double temperature;

    @Column(name = "created_at", nullable = false)
    @NonNull
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @NonNull
    private OffsetDateTime updatedAt;

    @PrePersist
    void assignId() {
        if (id == null) id = UUID.randomUUID().toString();
    }
}
