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

ALTER TABLE project_branches ADD COLUMN main BOOLEAN NOT NULL DEFAULT false;
UPDATE project_branches pb
SET main = true
FROM projects p
WHERE p.main_branch_id = pb.id;
ALTER TABLE projects DROP CONSTRAINT fk_projects_main_branch;
ALTER TABLE projects DROP COLUMN main_branch_id;
CREATE INDEX idx_project_branches_main ON project_branches(project_id, main);
