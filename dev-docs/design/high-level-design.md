# CI/CD Pipeline Management System

## System Overview

This document presents the system architecture of the CI/CD Pipeline Management System. The system follows a simplified two-service architecture designed for rapid development and deployment with minimal infrastructure complexity.

## System Architecture

The system provides a simplified architecture that removes complex infrastructure components while maintaining core functionality. This allows for rapid development and deployment with minimal operational overhead.

### System Architecture Diagram

```mermaid
graph TB
    %% Users
    User[👤 User]
    
    %% Single Application Instance
    subgraph AppInstance["🖥️ Application Instance"]
        CLI[CLI Tool<br/>Java 21 + Picocli]
        PipelineService[Pipeline Service<br/>Spring Boot 3.2+<br/>Validation & Planning]
        JobConsumerService[Job Consumer Service<br/>Spring Boot 3.2+<br/>Job Execution<br/>Could be in Docker]
        RabbitMQ[RabbitMQ<br/>Message Queue<br/>Job Processing]
    end
    
    %% External Database
    subgraph ExternalDB["💾 External Database"]
        PostgreSQL[(PostgreSQL 15+<br/>Primary Database<br/>Managed Service)]
    end
    
    %% User to CLI (Bidirectional)
    User <-->|"Commands & Responses"| CLI
    
    %% CLI to Pipeline Service (Bidirectional)
    CLI <-->|"Direct Method Calls"| PipelineService
    
    %% Pipeline Service to Database (Bidirectional)
    PipelineService <-->|"Store & Query Data"| PostgreSQL
    
    %% Pipeline Service to RabbitMQ (Bidirectional)
    PipelineService <-->|"Publish Jobs"| RabbitMQ
    
    %% Job Consumer Service to RabbitMQ (Bidirectional)
    JobConsumerService <-->|"Consume Jobs"| RabbitMQ
    
    %% Job Consumer Service to Database (Bidirectional)
    JobConsumerService <-->|"Store Job Results"| PostgreSQL
    
    
    %% Styling
    classDef userClass fill:#e1f5fe,stroke:#01579b,stroke-width:3px
    classDef appClass fill:#e8f5e8,stroke:#1b5e20,stroke-width:2px
    classDef dbClass fill:#fce4ec,stroke:#880e4f,stroke-width:2px
    classDef queueClass fill:#fff8e1,stroke:#f57c00,stroke-width:2px
    class User userClass
    class CLI,PipelineService,JobConsumerService appClass
    class PostgreSQL dbClass
    class RabbitMQ queueClass
```

### System Components


#### **Simplified Architecture**
- **Two Separate Services**: Pipeline Service and Job Consumer Service
- **Direct Method Calls**: No HTTP calls between components
- **Asynchronous Job Processing**: RabbitMQ for job queuing
- **PostgreSQL Database**: External database for data persistence
- **Internal Job Execution**: Jobs executed within Job Consumer Service
- **Minimal Dependencies**: Only PostgreSQL and RabbitMQ required

### Communication Patterns

#### **Request Flow**
1. **User** → **CLI** → **Pipeline Service** (direct method call)
2. **Pipeline Service** → **RabbitMQ** (publish job to queue)
3. **Pipeline Service** → **PostgreSQL Database** (store pipeline execution)
4. **Pipeline Service** → **CLI** (return execution ID immediately)
5. **Job Consumer Service** → **RabbitMQ** (consume job from queue)
6. **Job Consumer Service** → **Internal Execution** (execute job within service)
7. **Job Consumer Service** → **PostgreSQL Database** (store job results)

#### **Key Architecture Features**
- **No Kubernetes**: Single application instance
- **No HTTP Calls**: Direct method calls within same JVM
- **No Caching Layer**: In-memory processing
- **Simplified Database**: Direct PostgreSQL access without Redis
- **Simplified Queuing**: RabbitMQ for job processing only
- **Separate Services**: Two services for clear separation of concerns

### Service Responsibilities

#### **Pipeline Service**
- **Purpose**: Pipeline validation, planning, and job publishing
- **Functions**: 
  - YAML parsing and validation
  - Pipeline execution planning
  - Job queuing and publishing
  - Report generation
  - Data persistence
- **Connections**:
  - **PostgreSQL Database**: Store and query all data
  - **RabbitMQ**: Publish jobs to queue
  - **CLI**: Direct method calls for all operations

#### **Job Consumer Service**
- **Purpose**: Job consumption and execution
- **Functions**: 
  - Job consumption from queue
  - Internal job execution within service
  - Job monitoring and result collection
  - Job result storage
- **Connections**:
  - **RabbitMQ**: Consume jobs from queue
  - **PostgreSQL Database**: Store job results
- **Deployment**: Can be deployed as standalone JAR or in Docker container for better isolation and portability

### System Benefits

#### **Ultra-Simplified Deployment**
- **Two JARs**: Pipeline Service and Job Consumer Service
- **No Kubernetes**: No container orchestration needed
- **Minimal Dependencies**: Only PostgreSQL and RabbitMQ required
- **Local Development**: Run anywhere with Java 21, PostgreSQL, and RabbitMQ

#### **Minimal Complexity**
- **Two Services**: Clear separation of concerns
- **Direct Method Calls**: No HTTP or network complexity
- **In-Memory Processing**: No external service dependencies
- **Instant Setup**: Download and run both services

#### **Minimal Resource Requirements**
- **Two Services**: Pipeline Service and Job Consumer Service
- **External Database**: PostgreSQL for data persistence
- **Message Queue**: RabbitMQ for job processing
- **Low Memory**: In-memory processing with external database
- **Internal Execution**: Jobs executed within Job Consumer Service

### System Limitations

#### **Scalability Constraints**
- **Single Instance**: No horizontal scaling
- **Synchronous Processing**: Jobs block until completion
- **No Parallel Job Processing**: Limited concurrent execution
- **Single Point of Failure**: Application failure stops everything

#### **Performance Limitations**
- **In-Memory Processing**: Limited by available RAM
- **External Database**: PostgreSQL performance constraints
- **No Caching**: Repeated processing for same operations
- **Single Threaded**: Limited concurrent job execution

#### **Operational Limitations**
- **No High Availability**: Single instance only
- **No Load Balancing**: Cannot distribute load
- **Limited Monitoring**: Basic application monitoring only
- **Manual Recovery**: No automatic failover

### Future Enhancements

#### **Phase 1: Add Docker**
- Add Docker support for job execution
- Containerize job execution for isolation
- **Benefits**: Job isolation, environment consistency

#### **Phase 2: Add Kubernetes**
- Containerize the application
- Deploy to Kubernetes cluster
- Split into separate pods (Pipeline, Execution, Report)
- **Benefits**: Container orchestration, scaling

#### **Phase 3: Add Ingress Controller**
- Deploy Ingress Controller pod
- Replace direct CLI calls with HTTP API
- Implement LoadBalancer services
- **Benefits**: Centralized routing, external access

#### **Phase 4: Add Caching**
- Deploy Redis pod for caching
- Implement caching layer
- **Benefits**: Improved performance, reduced database load

#### **Phase 5: Add Advanced Features**
- Implement dead letter queues
- Add job retry logic
- Implement advanced monitoring
- **Benefits**: Production-ready features
