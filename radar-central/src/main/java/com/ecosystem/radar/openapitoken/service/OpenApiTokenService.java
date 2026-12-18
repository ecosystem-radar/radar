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

package com.ecosystem.radar.openapitoken.service;

import lombok.NonNull;

import com.ecosystem.radar.openapitoken.entity.OpenApiTokenEntity;
import com.ecosystem.radar.openapitoken.mapper.OpenApiTokenMapper;
import com.ecosystem.radar.openapitoken.model.OpenApiToken;
import com.ecosystem.radar.openapitoken.model.SaveOpenApiTokenRequest;
import com.ecosystem.radar.openapitoken.repository.OpenApiTokenRepository;
import com.ecosystem.radar.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class OpenApiTokenService {

    private final OpenApiTokenRepository repository;
    private final UserRepository userRepository;
    private final OpenApiTokenMapper mapper;

    @Transactional(readOnly = true)
    public OpenApiToken find(@NonNull String userId) {
        return repository.findByUser_Id(userId).map(mapper::fromEntityToModel).orElse(null);
    }

    @Transactional(readOnly = true)
    public OpenApiToken credentialFor(@NonNull String userId) {
        return repository.findByUser_Id(userId).map(mapper::fromEntityToModel).orElse(null);
    }

    /** One credential per user: saving replaces the token and provider settings. */
    public OpenApiToken save(@NonNull String userId, @NonNull SaveOpenApiTokenRequest request) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OpenApiToken model = mapper.fromSaveRequestToModel(request);
        model.setProviderType(normalizeType(model.getProviderType()));
        OpenApiTokenEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity == null) {
            entity = new OpenApiTokenEntity();
            entity.setUser(userRepository.getReferenceById(userId));
            entity.setCreatedAt(now);
        }
        mapper.updateEntityFromModel(model, entity);
        entity.setUpdatedAt(now);
        return mapper.fromEntityToModel(repository.save(entity));
    }

    private String normalizeType(@Nullable String providerType) {
        return providerType == null || providerType.isBlank() ? "openai" : providerType.trim();
    }

    public void delete(@NonNull String userId) {
        repository.findByUser_Id(userId).ifPresent(repository::delete);
    }
}
