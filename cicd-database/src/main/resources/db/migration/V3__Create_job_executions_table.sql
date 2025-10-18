-- Create job_executions table
CREATE TABLE job_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(255) NOT NULL UNIQUE,
    job_name VARCHAR(255) NOT NULL,
    stage_name VARCHAR(255) NOT NULL,
    pipeline_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED')),
    stage_execution_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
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
