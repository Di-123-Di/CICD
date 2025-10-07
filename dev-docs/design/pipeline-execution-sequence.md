# Pipeline Execution Sequence Diagram

This document describes the sequence of interactions when executing a valid YAML pipeline configuration file.

## Run Command (Pipeline Execution)

The following sequence diagram shows the complete flow when a user runs the actual pipeline execution command.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant PipelineService as Pipeline Service
    participant JobConsumerService as Job Consumer Service
    participant PostgreSQL as PostgreSQL Database
    participant RabbitMQ as RabbitMQ

    User->>CLI: java -jar cicd-cli.jar run pipeline.yaml
    CLI->>PipelineService: run(pipelineConfig)
    
    Note over PipelineService: Parse and validate YAML configuration
    PipelineService->>PipelineService: parseYamlConfiguration(pipelineConfig)
    PipelineService->>PipelineService: validateYamlSyntax()
    PipelineService->>PipelineService: validateStages()
    PipelineService->>PipelineService: validateJobs()
    PipelineService->>PipelineService: validateJobReferences()
    PipelineService->>PipelineService: validateCircularDependencies()
    PipelineService->>PipelineService: validateTypeMismatches()
    
    alt Validation successful
        Note over PipelineService: Generate execution plan
        PipelineService->>PipelineService: buildDependencyGraph()
        PipelineService->>PipelineService: topologicalSort()
        PipelineService->>PipelineService: createExecutionStages()
        
        Note over PipelineService: Store pipeline execution record
        PipelineService->>PostgreSQL: createPipelineExecution(pipelineConfig, executionPlan)
        PostgreSQL-->>PipelineService: executionId
        
        Note over PipelineService: Publish jobs to queue
        loop For each job in execution plan
            PipelineService->>RabbitMQ: publishJob(job)
            RabbitMQ-->>PipelineService: Job queued
        end
        
        PipelineService-->>CLI: Execution started (executionId)
        CLI-->>User: Pipeline execution started (executionId)
        
        Note over JobConsumerService: Consume and process jobs
        loop For each job in queue
            JobConsumerService->>RabbitMQ: consumeJob()
            RabbitMQ-->>JobConsumerService: Job message
            
            Note over JobConsumerService: Process job execution
            JobConsumerService->>PostgreSQL: updateJobStatus(jobId, "RUNNING")
            PostgreSQL-->>JobConsumerService: Job status updated
            
            JobConsumerService->>JobConsumerService: executeScript(job.script)
            JobConsumerService->>JobConsumerService: Run job script internally
            JobConsumerService->>JobConsumerService: JobResult(jobName, exitCode, output, error, duration)
            
            Note over JobConsumerService: Store job execution result
            JobConsumerService->>PostgreSQL: updateJobResult(jobId, jobResult)
            PostgreSQL-->>JobConsumerService: Job result stored
            
            JobConsumerService->>PostgreSQL: updateJobStatus(jobId, jobResult.getStatus())
            PostgreSQL-->>JobConsumerService: Final job status updated
        end
        
        Note over PipelineService: Generate execution report
        PipelineService->>PostgreSQL: queryJobResults(executionId)
        PostgreSQL-->>PipelineService: Job results
        PipelineService->>PipelineService: aggregateResults()
        PipelineService->>PipelineService: generateExecutionReport()
        
        Note over PipelineService: Store execution report
        PipelineService->>PostgreSQL: storeExecutionReport(executionId, report)
        PostgreSQL-->>PipelineService: Report stored
        
        PipelineService->>PostgreSQL: updatePipelineStatus(executionId, "COMPLETED")
        PostgreSQL-->>PipelineService: Pipeline status updated
        
    else Validation failed
        PipelineService-->>CLI: ValidationError(errors)
        CLI-->>User: Pipeline validation failed
    end
```

## Data Flow

### Pipeline Execution Data Flow

1. **Input**: YAML pipeline configuration file
2. **Validation**: Pipeline configuration validation and syntax checking
3. **Planning**: Execution plan generation with dependency resolution
4. **Storage**: Pipeline execution record creation in database
5. **Queuing**: Job publishing to RabbitMQ queue
6. **Execution**: Job consumption and internal execution
7. **Monitoring**: Real-time status updates and result storage
8. **Reporting**: Execution report generation and storage
9. **Output**: Execution summary and results

### Key Data Transformations

- **YAML → Parsed Configuration**: Raw YAML converted to structured configuration objects
- **Configuration → Execution Plan**: Dependency resolution and job ordering
- **Execution Plan → Job Queue**: Individual jobs published to message queue
- **Job Queue → Internal Execution**: Jobs consumed and executed within Job Consumer Service
- **Execution Results → Database Storage**: Job results and status stored persistently
- **Database Data → Execution Report**: Aggregated results formatted into reports

## System Components Description

#### **System Architecture Components**
- **User**: The end user executing the CLI command
- **CLI Application**: Main application entry point with direct method calls
- **Pipeline Service**: Handles validation, planning, and job publishing
- **Job Consumer Service**: Handles job consumption and execution
- **PostgreSQL Database**: External database for data persistence
- **RabbitMQ**: Message queue for job processing

#### **Key System Features**
- **No Kubernetes**: Two separate services
- **No HTTP Calls**: Direct method calls within same JVM
- **Simplified Database**: Direct PostgreSQL access without Redis
- **Asynchronous Job Processing**: RabbitMQ for job queuing
- **No Caching Layer**: In-memory processing
- **Two JARs**: Pipeline Service and Job Consumer Service