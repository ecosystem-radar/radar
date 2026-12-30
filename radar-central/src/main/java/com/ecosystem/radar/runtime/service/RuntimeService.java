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

package com.ecosystem.radar.runtime.service;

import lombok.NonNull;

import com.ecosystem.radar.runtime.dto.CreateRuntimeRequest;
import com.ecosystem.radar.runtime.dto.RuntimeDto;
import com.ecosystem.radar.runtime.entity.CustomRuntimeEntity;
import com.ecosystem.radar.runtime.repository.CustomRuntimeRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RuntimeService {
    private final CustomRuntimeRepository custom;
    private final RuntimeCatalogClient catalog;

    @Transactional(readOnly = true)
    public List<RuntimeDto> list() {
        List<RuntimeDto> result = new ArrayList<>(catalog.builtIn());
        for (CustomRuntimeEntity entity : custom.findAllByOrderByCreatedAtAsc()) {
            result.add(dto(entity));
        }
        return result;
    }

    @Transactional
    public RuntimeDto create(@NonNull CreateRuntimeRequest request) {
        String name = request.getName().trim();
        String version = request.getVersion().trim();
        String image = request.getImage().trim();
        if (name.isBlank() || version.isBlank() || image.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name, version and image are required");
        }
        if (catalog.builtIn().stream().anyMatch(item -> item.name().equals(name)
                && item.version().equals(version))
                || custom.findByNameAndVersion(name, version).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "runtime already exists: " + name + "@" + version);
        }
        CustomRuntimeEntity entity = new CustomRuntimeEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setName(name);
        entity.setVersion(version);
        entity.setImage(image);
        entity.setPort(request.getPort() == null || request.getPort() < 1 || request.getPort() > 65535
                ? 8000 : request.getPort());
        entity.setHealthPath(blank(request.getHealthPath()) ? "/health" : request.getHealthPath().trim());
        entity.setExecutePath(blank(request.getExecutePath()) ? "/execute" : request.getExecutePath().trim());
        entity.setDescription(request.getDescription() == null ? "" : request.getDescription().trim());
        entity.setCreatedAt(Instant.now());
        return dto(custom.save(entity));
    }

    @Transactional
    public void delete(@NonNull String id) {
        CustomRuntimeEntity entity = custom.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Runtime not found"));
        custom.delete(entity);
    }

    private RuntimeDto dto(CustomRuntimeEntity entity) {
        return new RuntimeDto(entity.getId().toString(), entity.getName(), entity.getVersion(),
                entity.getImage(), entity.getPort(), entity.getHealthPath(), entity.getExecutePath(),
                entity.getDescription(), false, List.of(entity.getName(), "runtime", "custom"));
    }

    private static boolean blank(@Nullable String value) { return value == null || value.isBlank(); }
}
