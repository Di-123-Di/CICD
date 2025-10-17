-- Add job_id column to job_executions table
ALTER TABLE job_executions ADD COLUMN job_id VARCHAR(255);

-- Create unique index on job_id
CREATE UNIQUE INDEX idx_job_executions_job_id ON job_executions (job_id);

-- Update existing records with generated UUIDs (if any exist)
-- This is safe to run even if the table is empty
UPDATE job_executions SET job_id = gen_random_uuid()::text WHERE job_id IS NULL;

-- Make job_id NOT NULL after updating existing records
ALTER TABLE job_executions ALTER COLUMN job_id SET NOT NULL;
