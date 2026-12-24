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

CREATE TABLE project_branches (
    id VARCHAR(36) PRIMARY KEY,
    project_id VARCHAR(36) NOT NULL,
    name VARCHAR(255) NOT NULL,
    kind VARCHAR(16) NOT NULL DEFAULT 'normal',
    commit_id VARCHAR(64),
    source_branch VARCHAR(255),
    merge_request VARCHAR(1024),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_branches_project_name UNIQUE (project_id, name),
    CONSTRAINT fk_project_branches_project
        FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE
);
CREATE INDEX idx_project_branches_project ON project_branches(project_id);
CREATE UNIQUE INDEX uq_project_branches_commit
    ON project_branches(project_id, commit_id)
    WHERE kind = 'commit';

INSERT INTO project_branches (id, project_id, name, kind, created_at) VALUES
    ('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000001',
     'main', 'main', now());

CREATE TABLE plan_execution_history (
    id VARCHAR(36) PRIMARY KEY,
    plan_id VARCHAR(1024) NOT NULL,
    branch_id VARCHAR(36) NOT NULL,
    plan_name VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    duration_ms BIGINT,
    state JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_plan_execution_history_branch
        FOREIGN KEY (branch_id) REFERENCES project_branches (id) ON DELETE CASCADE
);
CREATE INDEX idx_plan_execution_history_branch ON plan_execution_history(branch_id);
