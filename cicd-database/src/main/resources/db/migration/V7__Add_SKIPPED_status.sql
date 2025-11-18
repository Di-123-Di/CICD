-- Add SKIPPED status to all execution tables CHECK constraints
-- This migration updates the CHECK constraints to include 'SKIPPED' as a valid status value

-- For pipeline_executions table: drop and recreate constraint with SKIPPED
DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    -- Find the constraint name for status check
    SELECT conname INTO constraint_name
    FROM pg_constraint
    WHERE conrelid = 'pipeline_executions'::regclass
    AND contype = 'c'
    AND pg_get_constraintdef(oid) LIKE '%status%IN%'
    LIMIT 1;
    
    -- Drop the constraint if found
    IF constraint_name IS NOT NULL THEN
        EXECUTE 'ALTER TABLE pipeline_executions DROP CONSTRAINT ' || quote_ident(constraint_name);
    END IF;
END $$;

ALTER TABLE pipeline_executions 
ADD CONSTRAINT pipeline_executions_status_check 
CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED'));

-- For stage_executions table: drop and recreate constraint with SKIPPED
DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    SELECT conname INTO constraint_name
    FROM pg_constraint
    WHERE conrelid = 'stage_executions'::regclass
    AND contype = 'c'
    AND pg_get_constraintdef(oid) LIKE '%status%IN%'
    LIMIT 1;
    
    IF constraint_name IS NOT NULL THEN
        EXECUTE 'ALTER TABLE stage_executions DROP CONSTRAINT ' || quote_ident(constraint_name);
    END IF;
END $$;

ALTER TABLE stage_executions 
ADD CONSTRAINT stage_executions_status_check 
CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED'));

-- For job_executions table: drop and recreate constraint with SKIPPED
DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    SELECT conname INTO constraint_name
    FROM pg_constraint
    WHERE conrelid = 'job_executions'::regclass
    AND contype = 'c'
    AND pg_get_constraintdef(oid) LIKE '%status%IN%'
    LIMIT 1;
    
    IF constraint_name IS NOT NULL THEN
        EXECUTE 'ALTER TABLE job_executions DROP CONSTRAINT ' || quote_ident(constraint_name);
    END IF;
END $$;

ALTER TABLE job_executions 
ADD CONSTRAINT job_executions_status_check 
CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED'));

