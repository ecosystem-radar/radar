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

CREATE TABLE run_profiles (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_key VARCHAR(1024) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    feature_path VARCHAR(1024),
    ecosystem VARCHAR(255),
    plan_path VARCHAR(1024) NOT NULL,
    temporary_plan_path VARCHAR(1024),
    last_run_at TIMESTAMPTZ,
    last_run_success BOOLEAN,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_run_profiles_user_target UNIQUE (user_id, target_key)
);
CREATE INDEX idx_run_profiles_user ON run_profiles(user_id);
