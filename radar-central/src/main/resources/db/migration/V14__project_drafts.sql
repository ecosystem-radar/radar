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

-- Make the built-in radar project a regular row in a system organization.
INSERT INTO organizations (id, name, description)
SELECT gen_random_uuid(), 'Radar system', 'System organization for built-in radar projects'
WHERE NOT EXISTS (SELECT 1 FROM organizations WHERE name = 'Radar system');

INSERT INTO projects (id, name, description, organization_id)
SELECT gen_random_uuid(), 'radar-project', 'Built-in radar project',
       (SELECT id FROM organizations WHERE name = 'Radar system' ORDER BY id LIMIT 1)
WHERE NOT EXISTS (SELECT 1 FROM projects WHERE name = 'radar-project');

INSERT INTO project_integrations (id, name, type, integration_parameters, project_id)
SELECT gen_random_uuid(), 'radar-project', 'built_in',
       '{"path": "radar-project"}'::jsonb,
       p.id
FROM projects p
WHERE p.name = 'radar-project'
  AND NOT EXISTS (SELECT 1 FROM project_integrations i WHERE i.project_id = p.id);

-- A project draft is a physical copy of the project workspace. Edits are made
-- there and applied back to the project when the draft is accepted.
CREATE TABLE project_drafts (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    folder VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_drafts_project_name UNIQUE (project_id, name),
    CONSTRAINT uq_project_drafts_folder UNIQUE (folder),
    CONSTRAINT fk_project_drafts_project
        FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE
);
