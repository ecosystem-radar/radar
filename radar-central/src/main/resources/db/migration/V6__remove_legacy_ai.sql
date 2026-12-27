-- Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
-- Licensed under the Apache License, Version 2.0

-- The old AI console, agent server and provider-token settings were removed.
DROP TABLE IF EXISTS checkpoint_writes;
DROP TABLE IF EXISTS checkpoint_blobs;
DROP TABLE IF EXISTS checkpoints;
DROP TABLE IF EXISTS checkpoint_migrations;
DROP TABLE IF EXISTS chat_messages;
DROP TABLE IF EXISTS chat_sessions;
DROP TABLE IF EXISTS openapi_tokens;
