/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 * Licensed under the Apache License, Version 2.0
 */
package com.ecosystem.radar.usersettings.controller;

import org.springframework.lang.Nullable;

import com.ecosystem.radar.auth.service.AuthService;
import com.ecosystem.radar.usersettings.dto.UserSettingsDto;
import com.ecosystem.radar.usersettings.mapper.UserSettingsMapper;
import com.ecosystem.radar.usersettings.model.LayoutSettingsRequest;
import com.ecosystem.radar.usersettings.model.SaveUserSettingsRequest;
import com.ecosystem.radar.usersettings.service.UserSettingsService;
import jakarta.validation.Valid;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user-settings")
@RequiredArgsConstructor
public class UserSettingsController {

    private static final String COOKIE = "radar_user";

    private final UserSettingsService service;
    private final UserSettingsMapper mapper;
    private final AuthService authService;

    @GetMapping
    public UserSettingsDto get(@CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        return mapper.fromModelToDto(service.find(authService.userId(userId)));
    }

    @PatchMapping("/layout")
    public UserSettingsDto saveLayout(
            @NonNull @Valid @RequestBody LayoutSettingsRequest request,
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        String user = authService.userId(userId);
        return mapper.fromModelToDto(service.saveLayout(user, request));
    }

    @PutMapping
    public UserSettingsDto save(
            @NonNull @Valid @RequestBody SaveUserSettingsRequest request,
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        String user = authService.userId(userId);
        return mapper.fromModelToDto(service.save(user, request));
    }
}
