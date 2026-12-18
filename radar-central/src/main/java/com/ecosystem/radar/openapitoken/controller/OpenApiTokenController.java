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

package com.ecosystem.radar.openapitoken.controller;

import org.springframework.lang.Nullable;

import lombok.NonNull;

import com.ecosystem.radar.auth.service.AuthService;
import com.ecosystem.radar.openapitoken.dto.OpenApiTokenDto;
import com.ecosystem.radar.openapitoken.mapper.OpenApiTokenMapper;
import com.ecosystem.radar.openapitoken.model.OpenApiToken;
import com.ecosystem.radar.openapitoken.model.SaveOpenApiTokenRequest;
import com.ecosystem.radar.openapitoken.service.OpenApiTokenService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/openapi-token")
@RequiredArgsConstructor
public class OpenApiTokenController {

    private static final String COOKIE = "radar_user";

    private final OpenApiTokenService service;
    private final OpenApiTokenMapper mapper;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<OpenApiTokenDto> get(
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        UUID user = authService.userId(userId);
        OpenApiToken token = service.find(user);
        return token == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(mapper.fromModelToDto(token));
    }

    @PutMapping
    public OpenApiTokenDto save(
            @Valid @NonNull @RequestBody SaveOpenApiTokenRequest request,
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        UUID user = authService.userId(userId);
        return mapper.fromModelToDto(service.save(user, request));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        service.delete(authService.userId(userId));
    }
}
