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

-- Users belong to an organization (many-to-one).
-- Each project belongs to exactly one organization (one-to-one).
-- Existing demo rows are assigned to the first organization, or a fallback
-- organization is created first if legacy rows exist without one.
INSERT INTO organizations (id, name, description)
SELECT gen_random_uuid(), 'Default organization', 'Created while adding organization links'
WHERE (EXISTS (SELECT 1 FROM users) OR EXISTS (SELECT 1 FROM projects))
  AND NOT EXISTS (SELECT 1 FROM organizations);

ALTER TABLE users ADD COLUMN organization_id UUID;
UPDATE users
SET organization_id = (SELECT id FROM organizations ORDER BY id LIMIT 1)
WHERE organization_id IS NULL;
ALTER TABLE users ALTER COLUMN organization_id SET NOT NULL;
ALTER TABLE users
    ADD CONSTRAINT fk_users_organization
    FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE;

ALTER TABLE projects ADD COLUMN organization_id UUID;
UPDATE projects
SET organization_id = (SELECT id FROM organizations ORDER BY id LIMIT 1)
WHERE organization_id IS NULL;
ALTER TABLE projects ALTER COLUMN organization_id SET NOT NULL;
ALTER TABLE projects
    ADD CONSTRAINT uq_projects_organization UNIQUE (organization_id);
ALTER TABLE projects
    ADD CONSTRAINT fk_projects_organization
    FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE;
