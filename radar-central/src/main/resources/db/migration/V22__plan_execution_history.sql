-- Latest execution snapshot per plan.
CREATE TABLE plan_execution_history (
    id UUID PRIMARY KEY,
    plan_path VARCHAR(1024) NOT NULL UNIQUE,
    project_id VARCHAR(255) NOT NULL,
    plan_name VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    duration_ms BIGINT,
    state JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_plan_execution_history_project ON plan_execution_history(project_id);
