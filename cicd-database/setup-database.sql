-- =====================================================
-- CI/CD Pipeline Database Setup Script
-- =====================================================
-- This script drops all existing tables and recreates them
-- Use this for fresh database setup or complete reset
-- =====================================================

-- Drop existing tables in reverse dependency order
-- (child tables first, then parent tables)
DROP TABLE IF EXISTS job_executions CASCADE;
DROP TABLE IF EXISTS stage_executions CASCADE;
DROP TABLE IF EXISTS pipeline_executions CASCADE;

-- Drop any existing sequences
DROP SEQUENCE IF EXISTS pipeline_executions_id_seq CASCADE;
DROP SEQUENCE IF EXISTS stage_executions_id_seq CASCADE;
DROP SEQUENCE IF EXISTS job_executions_id_seq CASCADE;

-- =====================================================
-- Create Pipeline Executions Table
-- =====================================================
CREATE TABLE pipeline_executions (
    id BIGSERIAL PRIMARY KEY,
    pipeline_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED')),
    run_no INTEGER NOT NULL,
    git_hash VARCHAR(40),
    git_branch VARCHAR(255),
    git_repo VARCHAR(500),
    created_at TIMESTAMPTZ DEFAULT NOW() AT TIME ZONE 'UTC',
    updated_at TIMESTAMPTZ DEFAULT NOW() AT TIME ZONE 'UTC'
);

-- Create indexes for better performance
CREATE INDEX idx_pipeline_executions_pipeline_name ON pipeline_executions(pipeline_name);
CREATE INDEX idx_pipeline_executions_run_no ON pipeline_executions(pipeline_name, run_no);
CREATE INDEX idx_pipeline_executions_status ON pipeline_executions(status);
CREATE INDEX idx_pipeline_executions_git_hash ON pipeline_executions(git_hash);
CREATE INDEX idx_pipeline_executions_git_branch ON pipeline_executions(git_branch);
CREATE INDEX idx_pipeline_executions_start_time ON pipeline_executions(start_time);

-- Create unique constraint for pipeline name and run number
CREATE UNIQUE INDEX idx_pipeline_executions_unique_run ON pipeline_executions(pipeline_name, run_no);

-- =====================================================
-- Create Stage Executions Table
-- =====================================================
CREATE TABLE stage_executions (
    id BIGSERIAL PRIMARY KEY,
    pipeline_name VARCHAR(255) NOT NULL,
    stage_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED')),
    pipeline_execution_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW() AT TIME ZONE 'UTC',
    updated_at TIMESTAMPTZ DEFAULT NOW() AT TIME ZONE 'UTC',
    FOREIGN KEY (pipeline_execution_id) REFERENCES pipeline_executions(id) ON DELETE CASCADE
);

-- Create indexes for better performance
CREATE INDEX idx_stage_executions_pipeline_name ON stage_executions(pipeline_name);
CREATE INDEX idx_stage_executions_stage_name ON stage_executions(stage_name);
CREATE INDEX idx_stage_executions_pipeline_execution_id ON stage_executions(pipeline_execution_id);
CREATE INDEX idx_stage_executions_status ON stage_executions(status);
CREATE INDEX idx_stage_executions_start_time ON stage_executions(start_time);
CREATE INDEX idx_stage_executions_pipeline_stage ON stage_executions(pipeline_name, stage_name);

-- =====================================================
-- Create Job Executions Table
-- =====================================================
CREATE TABLE job_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(255) NOT NULL UNIQUE,
    job_name VARCHAR(255) NOT NULL,
    stage_name VARCHAR(255) NOT NULL,
    pipeline_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED')),
    stage_execution_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW() AT TIME ZONE 'UTC',
    updated_at TIMESTAMPTZ DEFAULT NOW() AT TIME ZONE 'UTC',
    FOREIGN KEY (stage_execution_id) REFERENCES stage_executions(id) ON DELETE CASCADE
);

-- Create indexes for better performance
CREATE INDEX idx_job_executions_job_id ON job_executions(job_id);
CREATE INDEX idx_job_executions_job_name ON job_executions(job_name);
CREATE INDEX idx_job_executions_stage_name ON job_executions(stage_name);
CREATE INDEX idx_job_executions_pipeline_name ON job_executions(pipeline_name);
CREATE INDEX idx_job_executions_stage_execution_id ON job_executions(stage_execution_id);
CREATE INDEX idx_job_executions_status ON job_executions(status);
CREATE INDEX idx_job_executions_start_time ON job_executions(start_time);
CREATE INDEX idx_job_executions_pipeline_stage_job ON job_executions(pipeline_name, stage_name, job_name);

-- =====================================================
-- Create Triggers for Updated At Timestamps
-- =====================================================

-- Function to update the updated_at column with UTC timezone
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    -- Use UTC timezone for consistency
    NEW.updated_at = NOW() AT TIME ZONE 'UTC';
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Create triggers for updated_at
CREATE TRIGGER update_pipeline_executions_updated_at 
    BEFORE UPDATE ON pipeline_executions 
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_stage_executions_updated_at 
    BEFORE UPDATE ON stage_executions 
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_job_executions_updated_at 
    BEFORE UPDATE ON job_executions 
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- =====================================================
-- Insert Sample Data (Optional)
-- =====================================================

-- Uncomment the following section if you want to insert sample data

/*
-- Sample Pipeline Execution
INSERT INTO pipeline_executions (pipeline_name, start_time, status, run_no, git_hash, git_branch, git_repo)
VALUES ('sample-pipeline', CURRENT_TIMESTAMP, 'PENDING', 1, 'abc123def456', 'main', 'https://github.com/company/sample-repo.git');

-- Sample Stage Execution
INSERT INTO stage_executions (pipeline_name, stage_name, start_time, status, pipeline_execution_id)
VALUES ('sample-pipeline', 'build', CURRENT_TIMESTAMP, 'PENDING', 1);

-- Sample Job Execution
INSERT INTO job_executions (job_id, job_name, stage_name, pipeline_name, start_time, status, stage_execution_id)
VALUES ('job-001', 'compile', 'build', 'sample-pipeline', CURRENT_TIMESTAMP, 'PENDING', 1);
*/

-- =====================================================
-- Grant Permissions (Adjust as needed)
-- =====================================================

-- Grant all privileges to cicd_user (adjust username as needed)
-- GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO cicd_user;
-- GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO cicd_user;

-- =====================================================
-- Verification Queries
-- =====================================================

-- Verify tables were created
SELECT table_name, table_type 
FROM information_schema.tables 
WHERE table_schema = 'public' 
AND table_name IN ('pipeline_executions', 'stage_executions', 'job_executions')
ORDER BY table_name;

-- Verify indexes were created
SELECT indexname, tablename 
FROM pg_indexes 
WHERE tablename IN ('pipeline_executions', 'stage_executions', 'job_executions')
ORDER BY tablename, indexname;

-- =====================================================
-- Set Database Timezone to UTC
-- =====================================================

-- Set the database timezone to UTC for this session
SET timezone = 'UTC';

-- =====================================================
-- Script Complete
-- =====================================================
-- The database schema has been created successfully!
-- All timestamp columns use TIMESTAMPTZ with UTC timezone.
-- You can now run the CI/CD application with the database.
