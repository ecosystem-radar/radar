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

package com.ecosystem.radar.auth.controller;

import org.springframework.lang.Nullable;

import lombok.NonNull;

import com.ecosystem.radar.auth.dto.AuthStatusDto;
import com.ecosystem.radar.auth.mapper.AuthMapper;
import com.ecosystem.radar.auth.model.AuthSession;
import com.ecosystem.radar.auth.model.LoginRequest;
import com.ecosystem.radar.auth.model.RegisterRequest;
import com.ecosystem.radar.auth.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String COOKIE = "radar_user";
    private final AuthService service;
    private final AuthMapper mapper;

    @GetMapping("/status")
    public AuthStatusDto status(@CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        return mapper.fromModelToDto(service.status(userId));
    }

    @PostMapping("/register")
    public AuthStatusDto register(@Valid @NonNull @RequestBody RegisterRequest request, @NonNull HttpServletResponse response) {
        AuthSession session = service.register(request);
        writeCookie(response, session);
        return mapper.fromModelToDto(session);
    }

    @PostMapping("/login")
    public AuthStatusDto login(@Valid @NonNull @RequestBody LoginRequest request, @NonNull HttpServletResponse response) {
        AuthSession session = service.login(request);
        writeCookie(response, session);
        return mapper.fromModelToDto(session);
    }

    @PostMapping("/logout")
    public void logout(@NonNull HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                ResponseCookie.from(COOKIE, "").path("/").maxAge(Duration.ZERO).httpOnly(true).sameSite("Lax").build().toString());
    }

    private void writeCookie(HttpServletResponse response, AuthSession session) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, session.getUserId().toString())
                .path("/").maxAge(Duration.ofDays(365)).httpOnly(true).sameSite("Lax").build().toString());
    }
}
