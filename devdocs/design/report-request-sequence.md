# Report Request Sequence Diagram

This document describes the sequence of interactions when processing a report request for pipeline execution data.

## Use Case: Successful Report Generation

The following sequence diagram shows the complete flow when a user requests a report (job, stage, or pipeline) with valid inputs and successful report generation.

```mermaid
sequenceDiagram
    participant User
    participant CLI
    participant ReportCmd as ReportCommand
    participant Validator as Request Validator
    participant Cache as Cache Manager
    participant Datastore
    participant Formatter as Report Formatter
    
    User->>CLI: cicd report --type=pipeline --id=exec-123
    CLI->>ReportCmd: execute()
    
    Note over ReportCmd: Validate request parameters
    ReportCmd->>Validator: validateRequest(type, id)
    Validator->>Validator: validateReportType()
    Validator->>Validator: validateReportId()
    Validator-->>ReportCmd: ValidationResult
    
    alt Valid request
        Note over ReportCmd: Check cache
        ReportCmd->>Cache: getCachedReport(id)
        Cache-->>ReportCmd: CachedReport or null
        
        alt Report not in cache
            Note over ReportCmd: Query stored report
            ReportCmd->>Datastore: getReport(id)
            Datastore-->>ReportCmd: StoredReport
            
            Note over ReportCmd: Format for display
            ReportCmd->>Formatter: formatForDisplay(report, format)
            Formatter->>Formatter: applyTemplate()
            Formatter-->>ReportCmd: FormattedOutput
            
            Note over ReportCmd: Cache formatted report
            ReportCmd->>Cache: cacheReport(id, formatted)
            
        else Report in cache
            ReportCmd->>ReportCmd: formatted = cachedReport
        end
        
        Note over ReportCmd: Display report
        ReportCmd->>CLI: print(formatted)
        CLI->>User: Display report
        
        ReportCmd-->>CLI: Exit code 0
        
    else Invalid request
        ReportCmd->>CLI: printError()
        CLI->>User: Error message
        ReportCmd-->>CLI: Exit code 1
    end
```

## Error Handling Flow

This section shows how the system handles invalid report requests and error conditions.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant ReportCmd as ReportCommand
    participant ReportParser as Report Request Parser
    participant Validator as Request Validator

    User->>CLI: java -jar cicd-cli.jar report --type=invalid --id=999
    CLI->>ReportCmd: execute()
    
    ReportCmd->>ReportParser: parseRequest(args)
    ReportParser-->>ReportCmd: ReportRequest
    
    ReportCmd->>Validator: validateRequest(reportRequest)
    Validator->>Validator: validateReportType("invalid")
    Note over Validator: Report type validation fails
    Validator-->>ReportCmd: ValidationResult<Error>
    
    ReportCmd->>ReportCmd: printValidationErrors(errors)
    ReportCmd-->>CLI: Exit code 1
    CLI-->>User: Error: Invalid report type
```

## Components Description

- **User**: The end user requesting a report
- **CLI Application**: Main application entry point
- **ReportCommand**: Command handler for report functionality
- **Report Request Parser**: Parses and validates report request parameters
- **Request Validator**: Validates report request against business rules
- **Query Engine**: Executes queries against the data store
- **Data Store**: Persistent storage for execution data and reports
- **Report Generator**: Generates reports from raw data
- **Report Formatter**: Formats reports for different output types
- **Cache Manager**: Manages report caching for performance

## Data Flow

1. **Input**: Report request parameters (type, ID, date range, etc.)
2. **Parsing**: Request parameters are parsed and validated
3. **Validation**: Request is validated for correctness and permissions
4. **Caching**: Check for existing cached report
5. **Querying**: If not cached, query data store for relevant data
6. **Generation**: Generate report from raw data with metrics and statistics
7. **Formatting**: Format report for output (JSON, HTML, PDF, etc.)
8. **Caching**: Store generated report in cache
9. **Storage**: Persist report in data store
10. **Output**: Return formatted report to user

## Report Types Supported

- **Pipeline Report**: Complete pipeline execution summary
- **Stage Report**: Individual stage execution details
- **Job Report**: Individual job execution with logs
- **Custom Reports**: User-defined report configurations
