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

package com.ecosystem.radar.auth.service;

import lombok.NonNull;

import com.ecosystem.radar.auth.model.AuthSession;
import com.ecosystem.radar.auth.model.LoginRequest;
import com.ecosystem.radar.auth.model.RegisterRequest;
import com.ecosystem.radar.organization.entity.OrganizationEntity;
import com.ecosystem.radar.organization.repository.OrganizationRepository;
import com.ecosystem.radar.user.entity.UserEntity;
import com.ecosystem.radar.user.repository.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public AuthSession status(@Nullable String userId) {
        AuthSession session = new AuthSession();
        session.setNeedsRegistration(userRepository.count() == 0);
        String id = parse(userId);
        if (id == null) {
            return session;
        }
        return userRepository.findById(id).map(this::session).orElse(session);
    }

    public AuthSession register(@NonNull RegisterRequest request) {
        if (userRepository.count() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is already complete");
        }
        OrganizationEntity organization = new OrganizationEntity();
        organization.setName(request.getOrganizationName());
        organization.setDescription("Created from registration");
        organization = organizationRepository.save(organization);

        UserEntity user = new UserEntity();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setOrganization(organization);
        user = userRepository.save(user);
        return session(user);
    }

    public AuthSession login(@NonNull LoginRequest request) {
        UserEntity user = userRepository.findByEmailIgnoreCase(request.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        return session(user);
    }

    @Transactional(readOnly = true)
    public String userId(@Nullable String cookie) {
        String id = parse(cookie);
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required");
        }
        if (!userRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required");
        }
        return id;
    }

    @Transactional(readOnly = true)
    public String optionalUserId(@Nullable String cookie) {
        String id = parse(cookie);
        return id != null && userRepository.existsById(id) ? id : null;
    }

    @Transactional(readOnly = true)
    public String organizationId(@NonNull String userId) {
        String id = parse(userId);
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required");
        }
        return userRepository.findById(id)
                .map(user -> user.getOrganization().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required"));
    }

    public AuthSession session(@NonNull UserEntity user) {
        AuthSession session = new AuthSession();
        session.setAuthenticated(true);
        session.setNeedsRegistration(false);
        session.setUserId(user.getId());
        session.setUserName(user.getName());
        session.setEmail(user.getEmail());
        session.setOrganizationId(user.getOrganization().getId());
        session.setOrganizationName(user.getOrganization().getName());
        session.setDefaultProject(user.getDefaultProject());
        return session;
    }

    private String parse(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
