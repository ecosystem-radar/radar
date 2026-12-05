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

-- The first attached project becomes the user's default project/filter.
ALTER TABLE users ADD COLUMN default_project VARCHAR(255);

UPDATE users u
SET default_project = (
    SELECT p.name FROM projects p
    WHERE p.organization_id = u.organization_id
    ORDER BY p.name
    LIMIT 1
)
WHERE u.default_project IS NULL;
