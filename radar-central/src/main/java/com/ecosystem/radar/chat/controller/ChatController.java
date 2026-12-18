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

package com.ecosystem.radar.chat.controller;

import org.springframework.lang.Nullable;

import lombok.NonNull;

import com.ecosystem.radar.auth.service.AuthService;
import com.ecosystem.radar.chat.dto.ChatSessionDto;
import com.ecosystem.radar.chat.mapper.ChatMapper;
import com.ecosystem.radar.chat.model.ChatMessageRequest;
import com.ecosystem.radar.chat.model.ChatSession;
import com.ecosystem.radar.chat.service.ChatSessionService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Stores the AI console session and transcript; the agent server does the work. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ChatController {

    private static final String COOKIE = "radar_user";

    private final ChatSessionService chatSessions;
    private final ChatMapper chatMapper;
    private final AuthService authService;

    @GetMapping("/chat/session")
    public ResponseEntity<ChatSessionDto> currentSession(
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        UUID user = authService.optionalUserId(userId);
        if (user == null) {
            return ResponseEntity.noContent().build();
        }
        ChatSession session = chatSessions.findForUser(user);
        return session == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(chatMapper.fromModelToDto(session));
    }

    /** Registers a live agent session and the ecosystem it is working on. */
    @PostMapping("/chat/session")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rememberSession(
            @RequestParam String sessionId,
            @RequestParam(required = false) @Nullable String ecosystemId,
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        UUID user = authService.optionalUserId(userId);
        if (user == null || sessionId.isBlank()) {
            return;
        }
        chatSessions.remember(user, sessionId);
        if (ecosystemId != null && !ecosystemId.isBlank()) {
            chatSessions.setEcosystemId(user, sessionId, ecosystemId);
        }
    }

    @PostMapping("/chat/message")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void appendMessage(
            @Valid @NonNull @RequestBody ChatMessageRequest request,
            @CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        UUID user = authService.optionalUserId(userId);
        if (user != null) {
            chatSessions.append(user, request.getSessionId(), request.getRole(), request.getText());
        }
    }

    @DeleteMapping("/chat/session")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgetSession(@CookieValue(value = COOKIE, required = false) @Nullable String userId) {
        UUID user = authService.optionalUserId(userId);
        if (user != null) {
            chatSessions.forget(user);
        }
    }
}
