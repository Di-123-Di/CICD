-- Add artifact_urls column to job_executions table
-- This column stores artifact URLs as a JSON array string
ALTER TABLE job_executions
ADD COLUMN artifact_urls TEXT;

-- Add comment to document the column
COMMENT ON COLUMN job_executions.artifact_urls IS 'JSON array of artifact URLs stored as text, e.g., ["http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file.jar"]';

