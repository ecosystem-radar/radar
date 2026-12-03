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

package com.ecosystem.radar.chat.mapper;

import com.ecosystem.radar.chat.dto.ChatMessageDto;
import com.ecosystem.radar.chat.dto.ChatSessionDto;
import com.ecosystem.radar.chat.entity.ChatMessageEntity;
import com.ecosystem.radar.chat.entity.ChatSessionEntity;
import com.ecosystem.radar.chat.model.ChatMessage;
import com.ecosystem.radar.chat.model.ChatSession;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ChatMapper {

    ChatSessionDto fromModelToDto(ChatSession session);

    ChatMessageDto fromModelToDto(ChatMessage message);

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "messages", ignore = true)
    ChatSession fromEntityToModel(ChatSessionEntity entity);

    ChatMessage fromEntityToModel(ChatMessageEntity entity);
}
