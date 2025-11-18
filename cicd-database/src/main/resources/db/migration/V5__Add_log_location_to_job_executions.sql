-- Add log_location column to job_executions table
-- This column stores the MINIO object path where job execution logs are stored
-- Format: logs/{pipelineName}/{runNo}/{stageName}/{jobName}/

-- Check if column already exists before adding (for idempotency)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 
        FROM information_schema.columns 
        WHERE table_name = 'job_executions' 
        AND column_name = 'log_location'
    ) THEN
        ALTER TABLE job_executions 
        ADD COLUMN log_location VARCHAR(500);
        
        -- Add comment to document the column
        COMMENT ON COLUMN job_executions.log_location IS 
            'MINIO object path prefix where job execution logs are stored. Format: logs/{pipelineName}/{runNo}/{stageName}/{jobName}/';
    END IF;
END $$;

