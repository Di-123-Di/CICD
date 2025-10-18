-- Create stage_executions table
CREATE TABLE stage_executions (
    id BIGSERIAL PRIMARY KEY,
    pipeline_name VARCHAR(255) NOT NULL,
    stage_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED')),
    pipeline_execution_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (pipeline_execution_id) REFERENCES pipeline_executions(id) ON DELETE CASCADE
);

-- Create indexes for better performance
CREATE INDEX idx_stage_executions_pipeline_name ON stage_executions(pipeline_name);
CREATE INDEX idx_stage_executions_stage_name ON stage_executions(stage_name);
CREATE INDEX idx_stage_executions_pipeline_execution_id ON stage_executions(pipeline_execution_id);
CREATE INDEX idx_stage_executions_status ON stage_executions(status);
CREATE INDEX idx_stage_executions_start_time ON stage_executions(start_time);
CREATE INDEX idx_stage_executions_pipeline_stage ON stage_executions(pipeline_name, stage_name);
