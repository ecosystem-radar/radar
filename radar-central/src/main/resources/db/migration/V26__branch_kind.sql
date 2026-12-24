-- Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
-- Licensed under the Apache License, Version 2.0

ALTER TABLE project_branches ADD COLUMN kind VARCHAR(16) NOT NULL DEFAULT 'normal';
ALTER TABLE project_branches ADD COLUMN commit_id VARCHAR(64);
ALTER TABLE project_branches ADD COLUMN source_branch VARCHAR(255);
ALTER TABLE project_branches ADD COLUMN merge_request VARCHAR(1024);
UPDATE project_branches SET kind = 'main' WHERE main = true;
ALTER TABLE project_branches DROP COLUMN main;
CREATE UNIQUE INDEX uq_project_branches_commit
    ON project_branches(project_id, commit_id)
    WHERE kind = 'commit';
