-- Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
-- Licensed under the Apache License, Version 2.0

CREATE TABLE project_branches (
    id UUID PRIMARY KEY,
    project_id VARCHAR(36) NOT NULL,
    name VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_branches_project_name UNIQUE (project_id, name),
    CONSTRAINT fk_project_branches_project
        FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE
);

INSERT INTO project_branches (id, project_id, name, created_at) VALUES
    ('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000001', 'main', now());

ALTER TABLE projects ADD COLUMN main_branch_id UUID;
UPDATE projects SET main_branch_id = '00000000-0000-0000-0000-000000000011'
    WHERE id = '00000000-0000-0000-0000-000000000001';
ALTER TABLE projects ALTER COLUMN main_branch_id SET NOT NULL;
ALTER TABLE projects ADD CONSTRAINT fk_projects_main_branch
    FOREIGN KEY (main_branch_id) REFERENCES project_branches (id)
    DEFERRABLE INITIALLY DEFERRED;

CREATE INDEX idx_project_branches_project ON project_branches(project_id);
