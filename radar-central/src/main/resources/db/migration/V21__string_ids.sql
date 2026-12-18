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

-- Identifiers are stored as strings, even when their values are generated from
-- UUIDs. Drop the foreign keys around the type changes, convert every UUID
-- column to VARCHAR(36), then restore the constraints.

ALTER TABLE users DROP CONSTRAINT IF EXISTS fk_users_organization;
ALTER TABLE projects DROP CONSTRAINT IF EXISTS fk_projects_organization;
ALTER TABLE chat_sessions DROP CONSTRAINT IF EXISTS fk_chat_sessions_user;
ALTER TABLE chat_messages DROP CONSTRAINT IF EXISTS fk_chat_messages_session;
ALTER TABLE openapi_tokens DROP CONSTRAINT IF EXISTS fk_openapi_tokens_user;
ALTER TABLE editor_theme_setting DROP CONSTRAINT IF EXISTS editor_theme_setting_active_theme_id_fkey;
ALTER TABLE plan_execution_history DROP CONSTRAINT IF EXISTS fk_plan_execution_history_branch;
ALTER TABLE user_settings DROP CONSTRAINT IF EXISTS fk_user_settings_user;

ALTER TABLE organizations ALTER COLUMN id TYPE VARCHAR(36) USING id::text;

ALTER TABLE users
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN organization_id TYPE VARCHAR(36) USING organization_id::text;

ALTER TABLE projects
    ALTER COLUMN organization_id TYPE VARCHAR(36) USING organization_id::text;

ALTER TABLE project_integrations ALTER COLUMN id TYPE VARCHAR(36) USING id::text;
ALTER TABLE project_runners ALTER COLUMN id TYPE VARCHAR(36) USING id::text;

ALTER TABLE chat_sessions
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;

ALTER TABLE chat_messages
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN session_id TYPE VARCHAR(36) USING session_id::text;

ALTER TABLE openapi_tokens
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;

ALTER TABLE custom_runtimes ALTER COLUMN id TYPE VARCHAR(36) USING id::text;
ALTER TABLE editor_theme ALTER COLUMN id TYPE VARCHAR(36) USING id::text;
ALTER TABLE editor_theme_setting
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN active_theme_id TYPE VARCHAR(36) USING active_theme_id::text;

ALTER TABLE project_branches ALTER COLUMN id TYPE VARCHAR(36) USING id::text;
ALTER TABLE plan_execution_history
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN branch_id TYPE VARCHAR(36) USING branch_id::text;

ALTER TABLE user_settings
    ALTER COLUMN id TYPE VARCHAR(36) USING id::text,
    ALTER COLUMN user_id TYPE VARCHAR(36) USING user_id::text;

ALTER TABLE users ADD CONSTRAINT fk_users_organization
    FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE;
ALTER TABLE projects ADD CONSTRAINT fk_projects_organization
    FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE;
ALTER TABLE chat_sessions ADD CONSTRAINT fk_chat_sessions_user
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
ALTER TABLE chat_messages ADD CONSTRAINT fk_chat_messages_session
    FOREIGN KEY (session_id) REFERENCES chat_sessions (id) ON DELETE CASCADE;
ALTER TABLE openapi_tokens ADD CONSTRAINT fk_openapi_tokens_user
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
ALTER TABLE editor_theme_setting ADD CONSTRAINT editor_theme_setting_active_theme_id_fkey
    FOREIGN KEY (active_theme_id) REFERENCES editor_theme (id);
ALTER TABLE plan_execution_history ADD CONSTRAINT fk_plan_execution_history_branch
    FOREIGN KEY (branch_id) REFERENCES project_branches (id) ON DELETE CASCADE;
ALTER TABLE user_settings ADD CONSTRAINT fk_user_settings_user
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
