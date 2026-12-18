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

package com.ecosystem.radar.chat.service;

import lombok.NonNull;
import com.ecosystem.radar.chat.entity.ChatMessageEntity;
import com.ecosystem.radar.chat.entity.ChatSessionEntity;
import com.ecosystem.radar.chat.mapper.ChatMapper;
import com.ecosystem.radar.chat.model.ChatMessage;
import com.ecosystem.radar.chat.model.ChatSession;
import com.ecosystem.radar.chat.repository.ChatMessageRepository;
import com.ecosystem.radar.chat.repository.ChatSessionRepository;
import com.ecosystem.radar.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ChatSessionService {

    private final ChatSessionRepository repository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ChatMapper mapper;
    private final ChatCheckpointCleanup checkpoints;

    @Transactional(readOnly = true)
    public ChatSession findForUser(@NonNull String userId) {
        ChatSessionEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity == null) {
            return null;
        }
        ChatSession session = mapper.fromEntityToModel(entity);
        List<ChatMessage> messages = messageRepository.findBySession_IdOrderByCreatedAtAsc(entity.getId())
                .stream()
                .map(message -> mapper.fromEntityToModel(message))
                .toList();
        session.setMessages(messages);
        return session;
    }

    /**
     * Keeps a single session per user: a different session id replaces the stored one
     * and drops its transcript, so the console can restore the latest conversation.
     */
    public ChatSession remember(@NonNull String userId, @NonNull String sessionId) {
        return mapper.fromEntityToModel(rememberEntity(userId, sessionId));
    }

    /**
     * Appends one transcript line, creating or replacing the session when needed.
     */
    public void append(@NonNull String userId, @NonNull String sessionId, @NonNull String role, @NonNull String text) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        ChatSessionEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity == null || !sessionId.equals(entity.getSessionId())) {
            entity = rememberEntity(userId, sessionId, now);
        } else {
            entity.setUpdatedAt(now);
        }
        ChatMessageEntity message = new ChatMessageEntity();
        message.setSession(entity);
        message.setRole(role);
        message.setText(text);
        message.setCreatedAt(now);
        messageRepository.save(message);
    }

    /**
     * Remembers the ecosystem the session is working on, so follow-up turns can edit it.
     */
    public void setEcosystemId(@NonNull String userId, @NonNull String sessionId, @NonNull String ecosystemId) {
        repository.findByUser_Id(userId)
                .filter(entity -> sessionId.equals(entity.getSessionId()))
                .ifPresent(entity -> {
                    entity.setEcosystemId(ecosystemId);
                    entity.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
                });
    }

    public void forget(@NonNull String userId) {
        repository.findByUser_Id(userId).ifPresent(entity -> {
            checkpoints.delete(entity.getSessionId());
            repository.delete(entity);
        });
    }

    private ChatSessionEntity rememberEntity(String userId, String sessionId) {
        return rememberEntity(userId, sessionId, OffsetDateTime.now(ZoneOffset.UTC));
    }

    private ChatSessionEntity rememberEntity(String userId, String sessionId, OffsetDateTime now) {
        ChatSessionEntity entity = repository.findByUser_Id(userId).orElse(null);
        if (entity == null) {
            entity = new ChatSessionEntity();
            entity.setUser(userRepository.getReferenceById(userId));
            entity.setCreatedAt(now);
        } else if (!sessionId.equals(entity.getSessionId())) {
            checkpoints.delete(entity.getSessionId());
            messageRepository.deleteBySession_Id(entity.getId());
            entity.setCreatedAt(now);
            entity.setEcosystemId(null);
        }
        entity.setSessionId(sessionId);
        entity.setName(sessionId);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }
}
