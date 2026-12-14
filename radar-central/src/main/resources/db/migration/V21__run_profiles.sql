-- Run profiles are per-user shortcuts for running a feature or an existing plan.
CREATE TABLE run_profiles (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_key VARCHAR(1024) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    feature_path VARCHAR(1024),
    ecosystem VARCHAR(255),
    plan_path VARCHAR(1024) NOT NULL,
    temporary_plan_path VARCHAR(1024),
    last_run_at TIMESTAMPTZ,
    last_run_success BOOLEAN,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_run_profiles_user_target UNIQUE (user_id, target_key)
);
CREATE INDEX idx_run_profiles_user ON run_profiles(user_id);
