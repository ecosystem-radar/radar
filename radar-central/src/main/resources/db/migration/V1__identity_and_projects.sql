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

CREATE TABLE organizations (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT
);

INSERT INTO organizations (id, name, description) VALUES
    ('00000000-0000-0000-0000-000000000002', 'Radar system',
     'System organization for managed radar projects');

CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(320) NOT NULL,
    organization_id VARCHAR(36) NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT fk_users_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE
);

CREATE TABLE runners (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    default_runner BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    attached_at TIMESTAMPTZ,
    last_seen_at TIMESTAMPTZ
);

CREATE TABLE projects (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    organization_id VARCHAR(36) NOT NULL,
    runner_id VARCHAR(36),
    CONSTRAINT fk_projects_organization
        FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT fk_projects_runner
        FOREIGN KEY (runner_id) REFERENCES runners (id) ON DELETE SET NULL
);
CREATE INDEX idx_projects_runner ON projects (runner_id);

INSERT INTO projects (id, name, description, organization_id) VALUES
    ('00000000-0000-0000-0000-000000000001', 'radar-project', 'Local radar project',
     '00000000-0000-0000-0000-000000000002');

CREATE TABLE project_integrations (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(255) NOT NULL,
    integration_parameters JSONB NOT NULL,
    project_id VARCHAR(36) NOT NULL,
    CONSTRAINT uq_project_integrations_project UNIQUE (project_id),
    CONSTRAINT fk_project_integrations_project
        FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE
);

INSERT INTO project_integrations (id, name, type, integration_parameters, project_id) VALUES
    ('00000000-0000-0000-0000-000000000003', 'radar-project', 'local',
     '{"path": "00000000-0000-0000-0000-000000000001"}'::jsonb,
     '00000000-0000-0000-0000-000000000001');
