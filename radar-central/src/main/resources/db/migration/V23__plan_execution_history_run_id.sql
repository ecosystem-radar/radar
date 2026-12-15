-- The history row is replaced by plan_path; run_id lets stale run callbacks be ignored.
ALTER TABLE plan_execution_history ADD COLUMN run_id VARCHAR(64);
