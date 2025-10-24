-- Remove DEFAULT CURRENT_TIMESTAMP from created_at and updated_at columns
-- These are now managed by JPA @PrePersist and @PreUpdate callbacks using TimeUtil.now()

ALTER TABLE pipeline_executions 
    ALTER COLUMN created_at DROP DEFAULT, 
    ALTER COLUMN updated_at DROP DEFAULT;

ALTER TABLE stage_executions 
    ALTER COLUMN created_at DROP DEFAULT, 
    ALTER COLUMN updated_at DROP DEFAULT;

ALTER TABLE job_executions 
    ALTER COLUMN created_at DROP DEFAULT, 
    ALTER COLUMN updated_at DROP DEFAULT;

-- Set session timezone to UTC
SET timezone = 'UTC';

