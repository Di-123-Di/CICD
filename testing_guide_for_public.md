# CI/CD System Testing Guide

This guide will walk you through testing the CI/CD system with your own project. The system now uses local RabbitMQ and PostgreSQL database for better performance and easier debugging.

## 📚 Related Documentation

- **[DATABASE_SETUP.md](DATABASE_SETUP.md)**: Database setup and configuration
- **[README.md](README.md)**: Project overview and installation



## Prerequisites

- Java 21+
- Maven 3.9+
- Docker (for job execution only)
  - **Important**: Make sure Docker Desktop is running before starting
- RabbitMQ (local installation)
  - **macOS**: `brew install rabbitmq`
  - **Linux**: `sudo apt install rabbitmq-server` (Ubuntu/Debian)
  - **Important**: Start RabbitMQ before running services
- Git
- Your project with `cicd-pipeline.yaml`
- All changes must be committed to Git

## 🔧 Environment Configuration

The system now uses environment variables for configuration. You'll need to set up your environment before starting the services.

### Pre-flight Checklist
Before starting the manual testing process, ensure:
- [ ] Docker Desktop is running (`docker ps` should work)
- [ ] No other services are using the ports configured in your `.env` file
- [ ] All project changes are committed to Git
- [ ] **Project is compiled and tested** (`mvn clean install` should succeed)
- [ ] Environment variables are configured (see Terminal 1 setup)


## Manual Testing Process (6 Terminals)

Run services manually for debugging and testing:

### Terminal 1️⃣: Database and RabbitMQ

**Purpose**: Start PostgreSQL database and verify RabbitMQ

**First, compile and test the project:**

```bash
cd /Users/di/tb-cicd
mvn clean install
lsof -ti:8080,8082,5432,5672,15672 | xargs kill -9
source .env
docker ps
echo 'YOUR_MAC_PASSWORD' | sudo -S launchctl bootstrap system /Library/LaunchDaemons/postgresql-17.plist 2>/dev/null || echo "PostgreSQL already running or started"
sleep 2
netstat -an | grep 5432
./setup-database.sh
rabbitmq-server -detached
```

---

### Terminal 2️⃣: Pipeline Service

**Purpose**: Orchestrates job execution and manages pipeline state

```bash
cd /Users/di/tb-cicd
source .env
cd cicd-pipeline-service
mvn spring-boot:run
```

### Terminal 3️⃣: Job Executor Service (Docker)

**Purpose**: Executes individual jobs inside Docker containers

```bash
cd /Users/di/tb-cicd
source .env
docker-compose up -d job-executor-service
docker logs -f cicd-job-executor-service
```



### Terminal 4️⃣: CI/CD Pipeline Execution

**Purpose**: Execute CI/CD pipeline commands and demonstrate execution flow

⚠️ **Wait until Terminal 2 and Terminal 3 both show "Started" messages before proceeding.**

#### Step 1: Execute Invalid Pipeline (Show Failure)

**First, demonstrate execution with an invalid configuration:**

```bash
cd /Users/di/tb-cicd
source .env
./cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run invalid-cicd-pipeline.yaml
```

**Expected Result**: Should show validation errors and fail gracefully.

#### Step 2: Execute Valid Pipeline (Show Success)

**Then, demonstrate successful execution:**

```bash
cd /Users/di/tb-cicd
source .env
./cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run cicd-pipeline.yaml
```

**Expected Result**: Should execute successfully and show job completion.

### Terminal 5️⃣: Monitor Pipeline Status

**Purpose**: Monitor pipeline execution and job status

```bash
cd /Users/di/tb-cicd
source .env
./cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar status
```

### Terminal 6️⃣: Generate Reports

**Purpose**: Generate and view execution reports

```bash
cd /Users/di/tb-cicd
source .env
./cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar report
```

## 🎯 Expected Results

### Successful Execution Flow

1. **Terminal 1**: PostgreSQL starts, database setup completes, RabbitMQ starts
2. **Terminal 2**: Pipeline Service starts and connects to database
3. **Terminal 3**: Job Executor Service starts in Docker container
4. **Terminal 4**: Pipeline execution shows success/failure as expected
5. **Terminal 5**: Status command shows current pipeline state
6. **Terminal 6**: Report generation shows execution history

### Key Success Indicators

- **Database**: `PostgreSQL 17.5` version info in Terminal 1
- **RabbitMQ**: `rabbitmqctl status` shows detailed status (no errors)
- **Pipeline Service**: `Started CicdPipelineServiceApplication` message
- **Job Executor**: `Started JobExecutorServiceApplication` message
- **Pipeline Execution**: Jobs complete successfully or fail with clear error messages

## 🔧 Troubleshooting

### Common Issues

1. **Port Conflicts**: Use `lsof -ti:PORT | xargs kill -9` to free ports
2. **Database Connection**: Ensure PostgreSQL is running on port 5432
3. **RabbitMQ Issues**: Check `rabbitmqctl status` for errors
4. **Docker Issues**: Ensure Docker Desktop is running
5. **Permission Issues**: Check file permissions and sudo access

### Service Health Checks

```bash
# Check PostgreSQL
netstat -an | grep 5432

# Check RabbitMQ
rabbitmqctl status

# Check Docker
docker ps

# Check services
curl http://localhost:8080/actuator/health
curl http://localhost:8082/job-executor/actuator/health
```

## 📝 Notes

- All services use local installations (PostgreSQL, RabbitMQ)
- Docker is only used for job execution
- Environment variables are loaded from `.env` file
- All changes must be committed to Git before testing
- Services must be started in the correct order