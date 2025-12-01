# Report Request Sequence Diagram

This document describes the sequence of interactions when requesting execution reports.

## Report Request (Pipeline/Stage/Job Reports)

The following sequence diagram shows the flow when a user requests a report for a specific execution, stage, or job.

```mermaid
sequenceDiagram
    participant User
    participant CLI as CLI Application<br/>(Local)
    participant PipelineService as Pipeline Service<br/>(K8s Pod)
    participant PostgreSQL as PostgreSQL Database<br/>(External)
    participant Formatter as Report Formatter
    
    Note over User: User can request any report type
    User->>CLI: cicd report --type=pipeline --id=exec-123
    Note over User: OR: cicd report --type=stage --id=stage-456
    Note over User: OR: cicd report --type=job --id=job-789
    
    CLI->>PipelineService: HTTP GET /api/reports?type={type}&id={id}
    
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
        PipelineService-->>CLI: HTTP 200 OK<br/>(ReportResponse with formatted report)
        CLI->>User: Display report (Pipeline/Stage/Job)
        
    else Invalid request
        PipelineService-->>CLI: HTTP 400 Bad Request<br/>(ErrorResponse)
        CLI->>User: Error message
    end
```

## Data Flow

### Report Request Data Flow

1. **Input**: Report request parameters sent via CLI command
2. **HTTP Request**: CLI sends HTTP GET request to Pipeline Service (K8s Pod)
3. **Processing**: Pipeline Service (K8s Pod) processes request
4. **Validation**: Pipeline Service validates request parameters
5. **Report Retrieval Strategy**:
   - **Pipeline Reports**: Check for stored report in PostgreSQL database (external) first
   - **Stage/Job Reports**: Query execution data from PostgreSQL and generate report on-demand
6. **Report Generation**: Pipeline Service generates report from raw data stored in PostgreSQL
7. **Formatting**: Format report for output using appropriate template
8. **HTTP Response**: Report data returned to CLI via HTTP response
9. **Display**: CLI displays formatted report to user

## System Components Description

#### **System Architecture Components**
- **User**: The end user requesting a report (pipeline, stage, or job)
- **CLI Application (Local)**: Local Java application handling user commands and HTTP requests
- **Pipeline Service (K8s Pod)**: Kubernetes Pod providing HTTP API for report generation and data queries
- **PostgreSQL Database (External)**: External database for data persistence
- **Report Formatter**: Formats reports for different output types (JSON, HTML, PDF, etc.)

## System Benefits

#### **Kubernetes-Based Architecture**
- **Kubernetes Deployment**: Pipeline Service runs as K8s Pod for scalability and reliability
- **HTTP API**: Standard RESTful API for service communication
- **External Services**: PostgreSQL runs outside K8s for flexibility and management
- **Cloud-Native**: Leverages Kubernetes for production scalability
- **Container Orchestration**: Automatic pod management and scaling

#### **Scalable and Maintainable**
- **HTTP Communication**: Standard RESTful API between CLI and Pipeline Service
- **External Database**: PostgreSQL accessible from K8s pods via network endpoints
- **Modular Design**: Independent deployment and scaling of components
- **Production Ready**: Kubernetes-based deployment for enterprise use

## System Limitations

#### **Performance Considerations**
- **No Caching**: Reports generated on-demand every time (can be enhanced with Redis)
- **Network Latency**: HTTP calls between CLI and Pipeline Service add latency
- **Database Queries**: Each report request may require multiple database queries
- **External Service Dependency**: Requires network access to external PostgreSQL

#### **Operational Complexity**
- **Kubernetes Required**: System requires K8s cluster for Pipeline Service
- **Service Discovery**: CLI must know Pipeline Service endpoint
- **Network Configuration**: Firewall and network policies required for external services

## Future Enhancements

#### **Phase 1: Add Caching**
- Deploy Redis for caching layer
- Implement report caching
- **Benefits**: Improved performance, reduced database load

#### **Phase 2: Advanced Kubernetes Features**
- Implement Horizontal Pod Autoscaler (HPA) for Pipeline Service
- Add Ingress for external access
- **Benefits**: Better resource utilization, automated scaling

#### **Phase 3: Advanced Features**
- Implement advanced monitoring and observability
- Add report scheduling and automation
- **Benefits**: Production-ready features, better operational visibility