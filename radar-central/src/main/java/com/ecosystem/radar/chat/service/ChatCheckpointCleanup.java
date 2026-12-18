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

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/**
 * The agent server checkpoints the ecosystem graph per chat session id in
 * LangGraph's own Postgres tables. A forgotten chat is never resumed, so its
 * thread rows are dropped with it.
 */
@Component
@RequiredArgsConstructor
public class ChatCheckpointCleanup {

    private final JdbcTemplate jdbc;

    public void delete(@Nullable String threadId) {
        if (threadId == null || threadId.isBlank() || !tablesPresent()) {
            return;
        }
        jdbc.update("DELETE FROM checkpoint_writes WHERE thread_id = ?", threadId);
        jdbc.update("DELETE FROM checkpoint_blobs WHERE thread_id = ?", threadId);
        jdbc.update("DELETE FROM checkpoints WHERE thread_id = ?", threadId);
    }

    private boolean tablesPresent() {
        Boolean present = jdbc.queryForObject(
                "SELECT to_regclass('public.checkpoints') IS NOT NULL", Boolean.class);
        return Boolean.TRUE.equals(present);
    }
}
