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

INSERT INTO projects (id, name, description, organization_id) VALUES
    ('00000000-0000-0000-0000-000000000004', 'hello-world',
     'Minimal project for trying Radar', '00000000-0000-0000-0000-000000000002');

INSERT INTO project_integrations (id, name, type, integration_parameters, project_id) VALUES
    ('00000000-0000-0000-0000-000000000005', 'hello-world', 'local',
     '{"path": "00000000-0000-0000-0000-000000000004"}'::jsonb,
     '00000000-0000-0000-0000-000000000004');

INSERT INTO project_branches (id, project_id, name, kind, created_at) VALUES
    ('00000000-0000-0000-0000-000000000014', '00000000-0000-0000-0000-000000000004',
     'main', 'main', now());
