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

CREATE TABLE custom_runtimes (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    version VARCHAR(64) NOT NULL,
    image VARCHAR(512) NOT NULL,
    port INTEGER NOT NULL,
    health_path VARCHAR(255) NOT NULL,
    execute_path VARCHAR(255) NOT NULL,
    description VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_custom_runtimes_name_version UNIQUE (name, version)
);
