# Pipeline Execution Sequence Diagram

This document describes the sequence of interactions when executing a valid YAML pipeline configuration file.

## Use Case: Successful Pipeline Execution

The following sequence diagram shows the complete flow when a user provides a valid YAML file and all stages/jobs execute successfully.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant DryrunCmd as DryrunCommand
    participant YamlParser as YAML Parser
    participant Validator as Pipeline Validator
    participant PlanGen as Execution Plan Generator
    participant Executor as Pipeline Executor
    participant Datastore as Data Store
    participant Docker as Docker Engine
    participant ReportGen as Report Generator

    User->>CLI: java -jar cicd-cli.jar dryrun pipeline.yaml
    CLI->>DryrunCmd: execute()
    
    Note over DryrunCmd: Initialize ANSI console for colored output
    DryrunCmd->>DryrunCmd: AnsiConsole.systemInstall()
    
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
            
            Note over DryrunCmd: Print execution plan
            DryrunCmd->>DryrunCmd: printExecutionPlan(executionPlan)
            DryrunCmd->>CLI: Output YAML execution plan
            
            Note over DryrunCmd: Execute pipeline (if not dryrun)
            DryrunCmd->>Executor: executePipeline(executionPlan)
            
            loop For each execution stage
                Executor->>Executor: prepareStage()
                
                loop For each job in stage
                    Executor->>Docker: pullImage(job.image)
                    Docker-->>Executor: Image ready
                    
                    Executor->>Docker: createContainer(job)
                    Docker-->>Executor: Container created
                    
                    Executor->>Docker: executeScript(job.script)
                    Docker->>Docker: Run job script
                    Docker-->>Executor: Job completed
                    
                    Executor->>Datastore: storeJobResult(job, result)
                    Datastore-->>Executor: Result stored
                end
                
                Executor->>Executor: finalizeStage()
            end
            
            Note over Executor: Generate execution report
            Executor->>ReportGen: generateExecutionReport()
            ReportGen->>Datastore: queryJobResults()
            Datastore-->>ReportGen: Job results
            ReportGen->>ReportGen: aggregateResults()
            ReportGen-->>Executor: ExecutionReport
            
            Executor->>Datastore: storeExecutionReport(report)
            Datastore-->>Executor: Report stored
            
            Executor-->>DryrunCmd: ExecutionResult.SUCCESS
            DryrunCmd-->>CLI: Exit code 0
            
        else Validation failed
            DryrunCmd->>DryrunCmd: printValidationErrors(errors)
            DryrunCmd-->>CLI: Exit code 1
        end
        
    else YAML parsing failed
        DryrunCmd->>DryrunCmd: printValidationErrors(errors)
        DryrunCmd-->>CLI: Exit code 1
    end
    
    Note over DryrunCmd: Cleanup
    DryrunCmd->>DryrunCmd: AnsiConsole.systemUninstall()
    
    CLI-->>User: Process completed
```

## Components Description

- **User**: The end user executing the CLI command
- **CLI Application**: Main application entry point
- **DryrunCommand**: Command handler for dryrun functionality
- **YAML Parser**: Parses and validates YAML configuration files
- **Pipeline Validator**: Validates pipeline configuration against business rules
- **Execution Plan Generator**: Creates execution plan with dependency resolution
- **Pipeline Executor**: Executes the actual pipeline jobs
- **Data Store**: Persistent storage for job results and reports
- **Docker Engine**: Container runtime for job execution
- **Report Generator**: Generates execution reports and summaries

## Data Flow

1. **Input**: YAML pipeline configuration file
2. **Parsing**: YAML file is parsed into PipelineConfiguration object
3. **Validation**: Configuration is validated for correctness and dependencies
4. **Planning**: Execution plan is generated with proper job ordering
5. **Execution**: Jobs are executed in Docker containers
6. **Storage**: Results are stored in the data store
7. **Reporting**: Execution report is generated and stored
8. **Output**: Success/failure status returned to user
