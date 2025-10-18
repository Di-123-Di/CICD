# RabbitMQ Setup and Configuration

This document describes the RabbitMQ infrastructure setup for the CI/CD pipeline system.

## Overview

RabbitMQ is used for asynchronous job processing in the CI/CD pipeline system. It provides reliable message queuing between the Pipeline Service and Job Executor Service.

## Architecture

### Message Flow

```
Pipeline Service → RabbitMQ Job Queue → Job Executor Service
Job Executor Service → RabbitMQ Status Queue → Pipeline Service
```

### Queues and Exchanges

#### Job Execution Queue
- **Queue Name**: `cicd.job.queue`
- **Exchange**: `cicd.job.exchange` (Direct)
- **Routing Key**: `job.execute`
- **Purpose**: Carries job execution messages from Pipeline Service to Job Executor Service

#### Job Status Queue
- **Queue Name**: `cicd.job.status.queue`
- **Exchange**: `cicd.job.status.exchange` (Direct)
- **Routing Key**: `job.status`
- **Purpose**: Carries job status updates from Job Executor Service to Pipeline Service

#### Dead Letter Queue
- **Queue Name**: `cicd.job.dlq`
- **Purpose**: Stores failed messages that exceeded retry limits

## Message Structures

### JobMessage
Contains all information needed for Docker job execution:

```json
{
  "jobId": "job-123",
  "executionId": "exec-456",
  "pipelineName": "test-pipeline",
  "stage": "build",
  "runNumber": 1,
  "job": {
    "name": "build-job",
    "image": "alpine:latest",
    "script": ["echo 'Hello World'"],
    "needs": []
  },
  "workingDirectory": "/workspace",
  "environment": {
    "NODE_ENV": "production"
  },
  "volumeMounts": {
    "/host/path": "/container/path"
  },
  "timeout": 300,
  "branch": "main",
  "commit": "abc123",
  "repositoryType": "GITHUB",
  "gitHubUrl": "https://github.com/test/repo",
  "dependencies": [],
  "messageId": "msg-789",
  "correlationId": "exec-456",
  "timestamp": "2024-01-01T10:00:00",
  "retryCount": 0,
  "maxRetries": 3,
  "priority": 0
}
```

### JobStatusMessage
Contains job execution status and results:

```json
{
  "jobId": "job-123",
  "executionId": "exec-456",
  "pipelineName": "test-pipeline",
  "stage": "build",
  "runNumber": 1,
  "status": "SUCCESS",
  "message": "Job completed successfully",
  "startTime": "2024-01-01T10:00:00",
  "endTime": "2024-01-01T10:05:00",
  "exitCode": 0,
  "output": "Hello World",
  "error": null,
  "messageId": "status-789",
  "correlationId": "exec-456",
  "timestamp": "2024-01-01T10:05:00",
  "retryCount": 0
}
```

## Configuration

### Docker Compose
RabbitMQ is configured in `docker-compose.yml`:

```yaml
rabbitmq:
  image: rabbitmq:3.12-management
  container_name: cicd-rabbitmq
  ports:
    - "5672:5672"   # AMQP port
    - "15672:15672" # Management UI
  environment:
    - RABBITMQ_DEFAULT_USER=admin
    - RABBITMQ_DEFAULT_PASS=admin
  networks:
    - cicd-network
  healthcheck:
    test: ["CMD", "rabbitmq-diagnostics", "ping"]
    interval: 30s
    timeout: 10s
    retries: 5
```

### Application Configuration
Both services are configured with RabbitMQ connection settings:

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

## Usage

### Publishing Job Messages

```java
@Autowired
private JobMessagePublisher jobMessagePublisher;

// Create job message
JobMessage jobMessage = new JobMessage("job-123", "exec-456", "pipeline", "stage", job);
jobMessage.setBranch("main");
jobMessage.setCommit("abc123");

// Publish to queue
boolean success = jobMessagePublisher.publishJob(jobMessage);
```

### Consuming Job Messages

```java
@RabbitListener(queues = RabbitMQConfig.JOB_QUEUE_NAME)
public void consumeJobMessage(JobMessage jobMessage) {
    // Process job message
    processJob(jobMessage);
}
```

### Publishing Status Messages

```java
@Autowired
private JobStatusPublisher jobStatusPublisher;

// Publish job start
jobStatusPublisher.publishJobStart("job-123", "exec-456", "pipeline", "stage", "Job started");

// Publish job success
jobStatusPublisher.publishJobSuccess("job-123", "exec-456", "pipeline", "stage", "Output", 0);

// Publish job failure
jobStatusPublisher.publishJobFailure("job-123", "exec-456", "pipeline", "stage", "Error", 1);
```

## Error Handling

### Retry Logic
- Messages are automatically retried up to 3 times
- Exponential backoff is used between retries
- Failed messages are sent to the dead letter queue

### Dead Letter Queue
- Messages that exceed retry limits are sent to `cicd.job.dlq`
- Manual intervention may be required for DLQ messages

## Monitoring

### Management UI
Access the RabbitMQ Management UI at `http://localhost:15672`
- Username: `admin`
- Password: `admin`

### Health Checks
Both services provide health check endpoints that include RabbitMQ connectivity:
- Pipeline Service: `http://localhost:8080/api/actuator/health`
- Job Executor Service: `http://localhost:8082/job-executor/actuator/health`

## Troubleshooting

### Common Issues

1. **Connection Refused**
   - Ensure RabbitMQ container is running
   - Check port 5672 is accessible
   - Verify credentials in application.yml

2. **Message Not Consumed**
   - Check queue bindings
   - Verify routing keys
   - Check consumer configuration

3. **Messages in DLQ**
   - Review error logs
   - Check message format
   - Verify consumer implementation

### Logs
Enable debug logging for RabbitMQ:

```yaml
logging:
  level:
    org.springframework.amqp: DEBUG
    com.rabbitmq: DEBUG
```

## Testing

### Unit Tests
Run the RabbitMQ configuration tests:

```bash
mvn test -Dtest=RabbitMQConfigTest
```

### Integration Tests
Use Testcontainers for integration testing with real RabbitMQ instances.

## Security Considerations

- Change default credentials in production
- Use SSL/TLS for encrypted connections
- Implement proper authentication and authorization
- Monitor message queues for suspicious activity
