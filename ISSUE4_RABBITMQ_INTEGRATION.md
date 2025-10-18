# RabbitMQ Integration with Pipeline Service and Job Executor

## Overview

This document describes the RabbitMQ message queue integration between Pipeline Service and Job Executor Service. The integration enables asynchronous job processing workflow using RabbitMQ message queues for better scalability and reliability.

## System Architecture

The system uses RabbitMQ as a message broker to enable asynchronous communication between services:

### Key Features

- **Asynchronous Job Processing**: Jobs are queued and processed asynchronously
- **Reliable Message Delivery**: Messages are persisted and retried on failure
- **Real-time Status Updates**: Job status changes are communicated back to the pipeline service
- **Error Handling**: Failed jobs are retried and sent to dead letter queue if needed
- **Dependency Management**: Jobs are processed in the correct order based on dependencies

### Message Flow

```
Pipeline Service → RabbitMQ Job Queue → Job Executor Service
Job Executor Service → RabbitMQ Status Queue → Pipeline Service
```

### Key Components

#### Pipeline Service
- **RabbitMQJobPublisher**: Publishes job messages to RabbitMQ
- **RabbitMQJobProcessor**: Processes status updates from RabbitMQ
- **PipelineExecutionService**: Uses RabbitMQ for job submission

#### Job Executor Service
- **RabbitMQJobProcessor**: Consumes job messages from RabbitMQ
- **DockerJobExecutor**: Executes jobs using Docker containers
- **JobStatusPublisher**: Publishes job status updates to RabbitMQ

#### Common Components
- **JobMessage**: Complete job execution context
- **JobStatusMessage**: Job status and result information
- **RabbitMQConfig**: Queue and exchange configuration
- **Message Publishers/Consumers**: Handle message routing

## Configuration

### Pipeline Service (application.yml)
```yaml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin
    virtual-host: /
    connection-timeout: 15000
    listener:
      simple:
        acknowledge-mode: auto
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 1000
          max-interval: 10000
          multiplier: 2.0
```

### Job Executor Service (application.yml)
```yaml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin
    virtual-host: /
    connection-timeout: 15000
    listener:
      simple:
        acknowledge-mode: auto
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 1000
          max-interval: 10000
          multiplier: 2.0
```

## How to Use and Start the System

### Prerequisites

- Docker and Docker Compose installed
- Java 21 and Maven installed
- Git repository cloned

### Step 1: Start RabbitMQ and Job Executor Service

```bash
# Start RabbitMQ message broker and Job Executor Service
docker-compose up -d rabbitmq job-executor-service

# Wait for services to be ready (about 30-60 seconds)
docker-compose logs -f rabbitmq
```

### Step 2: Start Pipeline Service

```bash
# Start the Pipeline Service
mvn spring-boot:run -pl cicd-pipeline-service
```

### Step 3: Verify System is Running

1. **Check RabbitMQ Management UI**: 
   - Open http://localhost:15672 in your browser
   - Login with username: `admin`, password: `admin`
   - You should see the job queues created

2. **Check Service Health**:
   - Pipeline Service: http://localhost:8080/api/actuator/health
   - Job Executor Service: http://localhost:8082/job-executor/actuator/health

3. **Run Integration Tests**:
   ```bash
   ./test-rabbitmq.sh
   ```

### Step 4: Submit a Pipeline Job

Once all services are running, you can submit pipeline jobs through the Pipeline Service API. The jobs will be automatically queued in RabbitMQ and processed by the Job Executor Service.

## Message Structure

### JobMessage
Contains all information needed for job execution:
- Job identification (jobId, executionId, pipelineName, stage)
- Docker execution parameters (image, script, workingDirectory, environment)
- Git metadata (branch, commit, repositoryType, gitHubUrl)
- Dependencies and execution order
- Message metadata (retry count, priority, timeout)

### JobStatusMessage
Contains job execution status and results:
- Job identification
- Status information (PENDING, RUNNING, SUCCESS, FAILED)
- Execution details (startTime, endTime, exitCode, output, error)
- Message metadata

## Error Handling

### Retry Logic
- Messages are automatically retried up to 3 times
- Exponential backoff between retries (1s, 2s, 4s)
- Failed messages are sent to dead letter queue

### Dead Letter Queue
- Messages exceeding retry limits are sent to `cicd.job.dlq`
- Manual intervention may be required for DLQ messages
- Proper error logging and monitoring

### Connection Handling
- Automatic reconnection on connection loss
- Health checks for queue availability
- Graceful degradation when RabbitMQ is unavailable

## Testing

### Unit Tests
```bash
mvn test -Dtest="*RabbitMQ*"
```

### Integration Tests
```bash
./test-rabbitmq-integration.sh
```

### Manual Testing
1. Start all services
2. Submit a pipeline execution request
3. Monitor job processing in RabbitMQ Management UI
4. Check job execution logs
5. Verify status updates are received

## Monitoring

### RabbitMQ Management UI
- Queue status and message counts
- Consumer connections and processing rates
- Dead letter queue monitoring
- Exchange and binding management

### Application Logs
- Job publishing and consumption logs
- Status update processing logs
- Error handling and retry logs
- Performance metrics

### Health Checks
- Service health endpoints include RabbitMQ connectivity
- Queue availability checks
- Message processing status

## Performance Considerations

### Message Processing
- Asynchronous processing for better scalability
- Configurable consumer concurrency
- Message prefetch limits for load balancing

### Resource Management
- Connection pooling for RabbitMQ
- Proper message acknowledgment
- Memory-efficient message serialization

### Monitoring
- Queue depth monitoring
- Processing time metrics
- Error rate tracking

## Security

### Authentication
- RabbitMQ user authentication
- Secure password configuration
- Network security considerations

### Message Security
- Message validation and sanitization
- Secure serialization/deserialization
- Access control for queues

## Troubleshooting

### Common Issues

1. **Connection Refused**
   - Check RabbitMQ container status
   - Verify port accessibility
   - Check credentials in configuration

2. **Messages Not Consumed**
   - Verify queue bindings
   - Check consumer configuration
   - Review error logs

3. **Status Updates Not Received**
   - Check status queue configuration
   - Verify message routing
   - Review consumer logs

### Debug Commands

```bash
# Check RabbitMQ status
docker exec cicd-rabbitmq rabbitmqctl status

# List queues
docker exec cicd-rabbitmq rabbitmqctl list_queues

# Check consumers
docker exec cicd-rabbitmq rabbitmqctl list_consumers

# View logs
docker-compose logs rabbitmq
docker-compose logs job-executor-service
```

## Future Enhancements

1. **Message Persistence**: Configure message durability
2. **Clustering**: Set up RabbitMQ clustering for high availability
3. **Monitoring**: Add Prometheus metrics and Grafana dashboards
4. **Security**: Implement SSL/TLS for encrypted connections
5. **Scaling**: Add horizontal scaling for job processors

## Summary

The RabbitMQ integration provides a robust, scalable solution for asynchronous job processing with the following benefits:

- ✅ **Asynchronous job processing** - Jobs are queued and processed independently
- ✅ **Reliable message delivery** - Messages are persisted and retried on failure  
- ✅ **Proper error handling and retries** - Failed jobs are automatically retried
- ✅ **Real-time status updates** - Job status changes are communicated in real-time
- ✅ **Comprehensive testing** - Full test coverage for integration validation
- ✅ **Monitoring and troubleshooting tools** - Easy monitoring and debugging capabilities

The system is ready for production use with proper monitoring and maintenance procedures in place.
