# Report Request Sequence Diagram

This document describes the sequence of interactions when requesting execution reports.

## Report Request (Pipeline/Stage/Job Reports)

The following sequence diagram shows the flow when a user requests a report for a specific execution, stage, or job.

```mermaid
sequenceDiagram
    participant User
    participant CLI
    participant PipelineService as Pipeline Service
    participant PostgreSQL as PostgreSQL Database
    participant Formatter as Report Formatter
    
    Note over User: User can request any report type
    User->>CLI: cicd report --type=pipeline --id=exec-123
    Note over User: OR: cicd report --type=stage --id=stage-456
    Note over User: OR: cicd report --type=job --id=job-789
    
    CLI->>PipelineService: getReport(type, id)
    
    Note over PipelineService: Validate request parameters
    PipelineService->>PipelineService: validateRequest(type, id)
    PipelineService->>PipelineService: validateReportType()
    PipelineService->>PipelineService: validateReportId()
    
    alt Valid request
        alt Report type is pipeline
            Note over PipelineService: Check for stored pipeline report
            PipelineService->>PostgreSQL: getStoredReport(executionId)
            PostgreSQL-->>PipelineService: StoredReport or null
            
            alt Stored report exists
                Note over PipelineService: Use stored report
                PipelineService->>PipelineService: report = storedReport
            else No stored report
                Note over PipelineService: Generate new pipeline report
                PipelineService->>PostgreSQL: getExecutionData(type, id)
                PostgreSQL-->>PipelineService: ExecutionData
                PipelineService->>PipelineService: generateReport(type, executionData)
                PipelineService->>PipelineService: aggregateMetrics()
                PipelineService->>PipelineService: calculateStatistics()
                PipelineService->>PipelineService: createRawReport()
                PipelineService->>PostgreSQL: storeExecutionReport(executionId, rawReport)
                PostgreSQL-->>PipelineService: Report stored
            end
        else Report type is stage or job
            Note over PipelineService: Generate stage/job report from data
            PipelineService->>PostgreSQL: getExecutionData(type, id)
            PostgreSQL-->>PipelineService: ExecutionData
            PipelineService->>PipelineService: generateReport(type, executionData)
            PipelineService->>PipelineService: aggregateMetrics()
            PipelineService->>PipelineService: calculateStatistics()
            PipelineService->>PipelineService: createRawReport()
        end
        
        Note over PipelineService: Format report for display
        PipelineService->>Formatter: formatForDisplay(report, format)
        Formatter->>Formatter: applyTemplate(type)
        Formatter->>Formatter: formatOutput()
        Formatter-->>PipelineService: FormattedOutput
        
        Note over PipelineService: Return report to user
        PipelineService-->>CLI: ReportResponse(formatted)
        CLI->>User: Display report (Pipeline/Stage/Job)
        
    else Invalid request
        PipelineService-->>CLI: ErrorResponse(validationErrors)
        CLI->>User: Error message
    end
```

## Data Flow

### Report Request Data Flow

1. **Input**: Report request parameters sent via CLI
2. **Direct Method Call**: CLI calls application directly via method call
3. **Processing**: Pipeline Service application processes request within same JVM
4. **Validation**: Pipeline Service application validates request parameters
5. **Report Retrieval Strategy**:
   - **Pipeline Reports**: Check for stored report in PostgreSQL database first
   - **Stage/Job Reports**: Query execution data and generate report on-demand
6. **Report Generation**: Pipeline Service application generates report from raw data
7. **Formatting**: Format report for output using appropriate template
8. **Response**: Report data returned directly to CLI

## System Components Description

#### **System Architecture Components**
- **User**: The end user requesting a report (pipeline, stage, or job)
- **CLI Application**: Main application entry point with direct method calls
- **Pipeline Service**: Handles report generation and data queries
- **PostgreSQL Database**: External database for data persistence
- **Report Formatter**: Formats reports for different output types (JSON, HTML, PDF, etc.)

## System Benefits

#### **Ultra-Simplified Architecture**
- **Two Services**: Pipeline Service and Job Consumer Service
- **No Kubernetes**: No container orchestration needed
- **Direct Method Calls**: CLI calls Pipeline Service directly
- **Minimal Dependencies**: Only PostgreSQL and RabbitMQ required

#### **Minimal Complexity**
- **Direct Method Calls**: CLI calls Pipeline Service directly
- **Simplified Database**: Direct PostgreSQL access without Redis
- **No Caching Layer**: In-memory processing
- **Two Services**: Pipeline Service and Job Consumer Service

## System Limitations

#### **Performance Limitations**
- **No Caching**: Reports generated on-demand every time
- **Single Instance**: No horizontal scaling
- **No Load Balancing**: Limited horizontal scaling
- **Single Service Endpoint**: No Ingress-based routing
- **No Cache Distribution**: No distributed caching
- **Resource Intensive**: More database queries per request

## Future Enhancements

#### **Phase 1: Add Caching**
- Deploy Redis pod for caching
- Implement caching layer
- **Benefits**: Improved performance, reduced database load

#### **Phase 2: Add Kubernetes**
- Containerize the application
- Deploy to Kubernetes cluster
- Split into separate pods
- **Benefits**: Container orchestration, scaling

#### **Phase 3: Add Advanced Features**
- Implement advanced monitoring
- Add report scheduling
- **Benefits**: Production-ready features