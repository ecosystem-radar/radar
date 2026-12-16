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

CREATE TABLE plan_execution_history (
    id UUID PRIMARY KEY,
    plan_id VARCHAR(1024) NOT NULL,
    branch_id UUID NOT NULL,
    plan_name VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    duration_ms BIGINT,
    state JSONB NOT NULL,
    run_id VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_plan_execution_history_plan_branch UNIQUE (plan_id, branch_id),
    CONSTRAINT fk_plan_execution_history_branch
        FOREIGN KEY (branch_id) REFERENCES project_branches (id) ON DELETE CASCADE
);
CREATE INDEX idx_plan_execution_history_branch ON plan_execution_history(branch_id);
