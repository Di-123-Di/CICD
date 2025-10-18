-- Create pipeline_executions table
CREATE TABLE pipeline_executions (
    id BIGSERIAL PRIMARY KEY,
    pipeline_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED')),
    run_no INTEGER NOT NULL,
    git_hash VARCHAR(40),
    git_branch VARCHAR(255),
    git_repo VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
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
