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

package com.ecosystem.radar.user.service;

import lombok.NonNull;

import com.ecosystem.radar.organization.entity.OrganizationEntity;
import com.ecosystem.radar.organization.repository.OrganizationRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.mapper.UserMapper;
import com.ecosystem.radar.user.model.CreateRequest;
import com.ecosystem.radar.user.model.UpdateRequest;
import com.ecosystem.radar.user.model.User;
import com.ecosystem.radar.user.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository repository;
    private final OrganizationRepository organizationRepository;
    private final UserMapper mapper;

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return repository.findAll().stream().map(mapper::fromEntityToModel).toList();
    }

    @Transactional(readOnly = true)
    public User findById(@NonNull String id) {
        return mapper.fromEntityToModel(findEntity(id));
    }

    public User create(@NonNull CreateRequest request) {
        User user = mapper.fromCreateRequestToModel(request);
        UserEntity entity = mapper.fromModelToEntity(user);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public User update(@NonNull String id, @NonNull UpdateRequest request) {
        UserEntity entity = findEntity(id);
        User incoming = mapper.fromUpdateRequestToModel(request);
        mapper.updateEntityFromModel(incoming, entity);
        entity.setOrganization(findOrganization(request.getOrganizationId()));
        return mapper.fromEntityToModel(repository.save(entity));
    }

    public void delete(@NonNull String id) {
        repository.delete(findEntity(id));
    }

    private OrganizationEntity findOrganization(String id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
    }

    private UserEntity findEntity(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }
}
