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

-- Provider settings live with the user instead of config.toml.
ALTER TABLE openapi_tokens
    ADD COLUMN provider_type VARCHAR(64) NOT NULL DEFAULT 'openai',
    ADD COLUMN model VARCHAR(255) NOT NULL DEFAULT 'deepseek-chat',
    ADD COLUMN temperature DOUBLE PRECISION NOT NULL DEFAULT 0;
