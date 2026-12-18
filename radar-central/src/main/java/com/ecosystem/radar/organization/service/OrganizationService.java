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

package com.ecosystem.radar.organization.service;

import lombok.NonNull;

import com.ecosystem.radar.organization.entity.OrganizationEntity;
import com.ecosystem.radar.organization.mapper.OrganizationMapper;
import com.ecosystem.radar.organization.model.CreateRequest;
import com.ecosystem.radar.organization.model.Organization;
import com.ecosystem.radar.organization.model.UpdateRequest;
import com.ecosystem.radar.organization.repository.OrganizationRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class OrganizationService {

    private final OrganizationRepository repository;
    private final OrganizationMapper mapper;

    @Transactional(readOnly = true)
    public List<Organization> findAll() {
        return repository.findAll().stream().map(mapper::fromEntityToModel).toList();
    }

    @Transactional(readOnly = true)
    public Organization findById(@NonNull String id) {
        return mapper.fromEntityToModel(findEntity(id));
    }

    public Organization create(@NonNull CreateRequest request) {
        Organization organization = mapper.fromCreateRequestToModel(request);
        OrganizationEntity saved = repository.save(mapper.fromModelToEntity(organization));
        return mapper.fromEntityToModel(saved);
    }

    public Organization update(@NonNull String id, @NonNull UpdateRequest request) {
        OrganizationEntity entity = findEntity(id);
        Organization incoming = mapper.fromUpdateRequestToModel(request);
        mapper.updateEntityFromModel(incoming, entity);
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public void delete(@NonNull String id) {
        repository.delete(findEntity(id));
    }

    private OrganizationEntity findEntity(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }
}
