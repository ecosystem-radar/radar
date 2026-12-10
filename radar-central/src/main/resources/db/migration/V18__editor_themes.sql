-- Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
--
-- Licensed under the Apache License, Version 2.0 (the "License");
-- you may not use this file except in compliance with the License.
-- You may obtain a copy of the License at
--
--     http://www.apache.org/licenses/LICENSE-2.0
--
-- Unless required by applicable law or agreed to in writing, software
-- distributed under the License is distributed on an "AS IS" BASIS,
-- WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
-- See the License for the specific language governing permissions and
-- limitations under the License.

CREATE TABLE editor_theme (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    slug VARCHAR(160) NOT NULL,
    appearance VARCHAR(16) NOT NULL,
    schema_version INTEGER NOT NULL,
    definition JSONB NOT NULL,
    builtin BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_editor_theme_slug UNIQUE (slug)
);

CREATE TABLE editor_theme_setting (
    id UUID PRIMARY KEY,
    active_theme_id UUID NOT NULL REFERENCES editor_theme(id)
);

CREATE TABLE editor_language (
    id VARCHAR(32) PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    extensions VARCHAR(255) NOT NULL,
    tokenizer_key VARCHAR(32) NOT NULL,
    builtin BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO editor_language (id, name, extensions, tokenizer_key, builtin) VALUES
    ('rfl', 'Radar Feature Language', '.rfl', 'rfl', TRUE),
    ('json', 'JSON', '.json', 'json', TRUE),
    ('yaml', 'YAML', '.yaml,.yml', 'yaml', TRUE),
    ('python', 'Python', '.py', 'python', TRUE),
    ('txt', 'Plain text', '.txt', 'plain', TRUE);
