# Pipeline Execution Sequence Diagram

This document describes the sequence of interactions when executing a valid YAML pipeline configuration file.

## Use Case: Dryrun Command

The following sequence diagram shows the complete flow when a user runs the dryrun command to validate and preview pipeline execution.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant DryrunCmd as DryrunCommand
    participant YamlParser as YAML Parser
    participant Validator as Pipeline Validator
    participant PlanGen as Execution Plan Generator

    User->>CLI: java -jar cicd-cli.jar dryrun pipeline.yaml
    CLI->>DryrunCmd: execute()
    
    Note over DryrunCmd: Resolve file path
    DryrunCmd->>DryrunCmd: resolveFilePath(filePath)
    
    Note over DryrunCmd: Parse YAML configuration
    DryrunCmd->>YamlParser: parseFileWithLocation(filename)
    YamlParser->>YamlParser: Read and parse YAML file
    YamlParser->>YamlParser: Validate YAML syntax
    YamlParser-->>DryrunCmd: ValidationResult<PipelineConfiguration>
    
    alt YAML parsing successful
        Note over DryrunCmd: Validate pipeline configuration
        DryrunCmd->>Validator: validate(pipelineConfig)
        Validator->>Validator: validateStages()
        Validator->>Validator: validateJobs()
        Validator->>Validator: validateJobReferences()
        Validator->>Validator: validateCircularDependencies()
        Validator->>Validator: validateTypeMismatches()
        Validator-->>DryrunCmd: ValidationResult<Void>
        
        alt Validation successful
            Note over DryrunCmd: Generate execution plan
            DryrunCmd->>PlanGen: generateExecutionPlan(pipelineConfig)
            PlanGen->>PlanGen: buildDependencyGraph()
            PlanGen->>PlanGen: topologicalSort()
            PlanGen->>PlanGen: createExecutionStages()
            PlanGen-->>DryrunCmd: ExecutionPlan
            
            Note over DryrunCmd: Print execution plan (YAML output)
            DryrunCmd->>DryrunCmd: printExecutionPlan(executionPlan)
            DryrunCmd->>CLI: Output YAML execution plan
            
            DryrunCmd-->>CLI: Exit code 0
            
        else Validation failed
            DryrunCmd->>DryrunCmd: printValidationErrors(errors)
            DryrunCmd-->>CLI: Exit code 1
        end
        
    else YAML parsing failed
        DryrunCmd->>DryrunCmd: printValidationErrors(errors)
        DryrunCmd-->>CLI: Exit code 1
    end
    
    CLI-->>User: Process completed
```

## Use Case: Run Command (Actual Pipeline Execution)

The following sequence diagram shows the complete flow when a user runs the actual pipeline execution command with database storage.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant RunCmd as RunCommand
    participant YamlParser as YAML Parser
    participant Validator as Pipeline Validator
    participant PlanGen as Execution Plan Generator
    participant Executor as Pipeline Executor
    participant Database as PostgreSQL Database
    participant Docker as Docker Engine
    participant ReportGen as Report Generator

    User->>CLI: java -jar cicd-cli.jar run pipeline.yaml
    CLI->>RunCmd: execute()
    
    Note over RunCmd: Resolve file path
    RunCmd->>RunCmd: resolveFilePath(filePath)
    
    Note over RunCmd: Parse YAML configuration
    RunCmd->>YamlParser: parseFileWithLocation(filename)
    YamlParser->>YamlParser: Read and parse YAML file
    YamlParser->>YamlParser: Validate YAML syntax
    YamlParser-->>RunCmd: ValidationResult<PipelineConfiguration>
    
    alt YAML parsing successful
        Note over RunCmd: Validate pipeline configuration
        RunCmd->>Validator: validate(pipelineConfig)
        Validator->>Validator: validateStages()
        Validator->>Validator: validateJobs()
        Validator->>Validator: validateJobReferences()
        Validator->>Validator: validateCircularDependencies()
        Validator->>Validator: validateTypeMismatches()
        Validator-->>RunCmd: ValidationResult<Void>
        
        alt Validation successful
            Note over RunCmd: Generate execution plan
            RunCmd->>PlanGen: generateExecutionPlan(pipelineConfig)
            PlanGen->>PlanGen: buildDependencyGraph()
            PlanGen->>PlanGen: topologicalSort()
            PlanGen->>PlanGen: createExecutionStages()
            PlanGen-->>RunCmd: ExecutionPlan
            
            Note over RunCmd: Store pipeline execution record
            RunCmd->>Database: createPipelineExecution(pipelineConfig, executionPlan)
            Database-->>RunCmd: executionId
            
            Note over RunCmd: Execute pipeline with database logging
            RunCmd->>Executor: executePipeline(executionPlan, executionId)
            
            loop For each execution stage
                Executor->>Executor: prepareStage()
                Executor->>Database: updateStageStatus(executionId, stageName, "RUNNING")
                Database-->>Executor: Stage status updated
                
                loop For each job in stage
                    Note over Executor: Start job execution
                    Executor->>Database: createJobExecution(executionId, jobName, "PENDING")
                    Database-->>Executor: jobExecutionId
                    
                    Executor->>Docker: pullImage(job.image)
                    Docker-->>Executor: Image ready
                    
                    Executor->>Docker: createContainer(job)
                    Docker-->>Executor: Container created
                    
                    Executor->>Database: updateJobStatus(jobExecutionId, "RUNNING")
                    Database-->>Executor: Job status updated
                    
                    Executor->>Docker: executeScript(job.script)
                    Docker->>Docker: Run job script
                    Docker-->>Executor: JobResult(jobName, exitCode, output, error, duration)
                    
                    Note over Executor: Store job execution result
                    Executor->>Database: updateJobResult(jobExecutionId, jobResult)
                    Database-->>Executor: Job result stored
                    
                    Executor->>Database: updateJobStatus(jobExecutionId, jobResult.getStatus())
                    Database-->>Executor: Final job status updated
                end
                
                Executor->>Database: updateStageStatus(executionId, stageName, "COMPLETED")
                Database-->>Executor: Stage status updated
                Executor->>Executor: finalizeStage()
            end
            
            Note over Executor: Generate and store execution report
            Executor->>ReportGen: generateExecutionReport(executionId)
            ReportGen->>Database: queryJobResults(executionId)
            Database-->>ReportGen: Job results
            ReportGen->>ReportGen: aggregateResults()
            ReportGen-->>Executor: ExecutionReport
            
            Executor->>Database: storeExecutionReport(executionId, report)
            Database-->>Executor: Report stored
            
            Executor->>Database: updatePipelineStatus(executionId, "COMPLETED")
            Database-->>Executor: Pipeline status updated
            
            Executor-->>RunCmd: ExecutionResult.SUCCESS
            RunCmd->>RunCmd: printExecutionSummary(executionId, report)
            RunCmd-->>CLI: Exit code 0
            
        else Validation failed
            RunCmd->>RunCmd: printValidationErrors(errors)
            RunCmd-->>CLI: Exit code 1
        end
        
    else YAML parsing failed
        RunCmd->>RunCmd: printValidationErrors(errors)
        RunCmd-->>CLI: Exit code 1
    end
    
    CLI-->>User: Process completed
```

## Components Description

### Dryrun Command Components
- **User**: The end user executing the CLI command
- **CLI Application**: Main application entry point
- **DryrunCommand**: Command handler for dryrun functionality (validation and preview only)
- **YAML Parser**: Parses and validates YAML configuration files
- **Pipeline Validator**: Validates pipeline configuration against business rules
- **Execution Plan Generator**: Creates execution plan with dependency resolution

### Run Command Components
- **User**: The end user executing the CLI command
- **CLI Application**: Main application entry point
- **RunCommand**: Command handler for actual pipeline execution
- **YAML Parser**: Parses and validates YAML configuration files
- **Pipeline Validator**: Validates pipeline configuration against business rules
- **Execution Plan Generator**: Creates execution plan with dependency resolution
- **Pipeline Executor**: Executes the actual pipeline jobs in Docker containers
- **PostgreSQL Database**: Persistent storage for execution records, job results, and reports
- **Docker Engine**: Container runtime for job execution
- **Report Generator**: Generates execution reports and summaries

## Data Flow

### Dryrun Command Flow
1. **Input**: YAML pipeline configuration file
2. **Parsing**: YAML file is parsed into PipelineConfiguration object
3. **Validation**: Configuration is validated for correctness and dependencies
4. **Planning**: Execution plan is generated with proper job ordering
5. **Output**: YAML execution plan printed to console
6. **Result**: Success/failure status returned to user

### Run Command Flow
1. **Input**: YAML pipeline configuration file
2. **Parsing**: YAML file is parsed into PipelineConfiguration object
3. **Validation**: Configuration is validated for correctness and dependencies
4. **Planning**: Execution plan is generated with proper job ordering
5. **Database Setup**: Pipeline execution record created in database
6. **Execution**: Jobs are executed in Docker containers with real-time database logging
7. **Storage**: Job results, status updates, and execution metadata stored in database
8. **Reporting**: Execution report is generated and stored in database
9. **Output**: Execution summary printed to console
10. **Result**: Success/failure status returned to user

