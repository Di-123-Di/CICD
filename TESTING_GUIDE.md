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

### 🌍 Timezone Configuration

The system automatically uses your local timezone for all timestamps. No configuration is needed - timestamps will be displayed in your local time zone automatically.

- **Automatic**: System uses your machine's local timezone
- **Manual Override**: Set `TZ` environment variable if needed (e.g., `export TZ=Asia/Shanghai`)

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
echo 'DImuhappy32!' | sudo -S launchctl bootstrap system /Library/LaunchDaemons/postgresql-17.plist 2>/dev/null || echo "PostgreSQL already running or started"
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

# Load environment variables
source .env
cd /Users/di/tb-cicd/cicd-cli

# Run invalid pipeline (will show execution failure)
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="run --file /Users/di/Downloads/DistributedSkiResortSystem/invalid-cicd-pipeline.yaml -v"
```

#### Step 2: Execute Valid Pipeline (Show Success)

**After showing failure, run the valid pipeline:**

```bash
# Run the valid pipeline
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="run --file /Users/di/Downloads/DistributedSkiResortSystem/cicd-pipeline.yaml -v"
```

---

### Terminal 5️⃣: Job Container Logs (Detailed Output)

**Purpose**: View detailed execution logs from individual job containers

⚠️ **This terminal is only needed when running the actual pipeline execution (Step 2), not for validation (Step 1).**

**⏰ IMPORTANT TIMING**: 
- **Only start Terminal 5 after Terminal 4 runs the `run` command (Step 2)**
- **Wait for Terminal 4 to show "Status: RUNNING"** before opening Terminal 5
- If you get "docker logs requires 1 argument" error, it means no job containers exist yet
- Wait a few seconds after Terminal 4 starts, then try Terminal 5


**All Jobs Monitoring**:
```bash
cd /Users/di/tb-cicd
for container in $(docker ps -a --filter "name=job-executor-" -q); do
  echo "=== JOB CONTAINER: $container ==="
  docker logs -f $container &
done
wait
```

**macOS Note**: macOS doesn't have the `watch` command by default. Install it with:
```bash
brew install watch
```

---

### Terminal 6️⃣: Database Monitoring (Optional)

**Purpose**: Monitor database records and job execution status

⚠️ **This terminal is only needed when running the actual pipeline execution (Step 2), not for validation (Step 1).**

```bash
cd /Users/di/tb-cicd

# 1. View database list
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "\l"

# 2. View job execution records
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT * FROM job_executions ORDER BY id DESC LIMIT 10;"

# 3. View pipeline execution records
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT * FROM pipeline_executions ORDER BY id DESC LIMIT 10;"

# 4. View stage execution records
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT * FROM stage_executions ORDER BY id DESC LIMIT 10;"
```

**Additional Useful Queries**:

```bash
# View latest job status
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, created_at FROM job_executions ORDER BY created_at DESC LIMIT 5;"

# Count tasks by status
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT status, COUNT(*) as count FROM job_executions GROUP BY status;"

# View failed tasks
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, error_message FROM job_executions WHERE status = 'FAILED' ORDER BY created_at DESC;"

# View running tasks
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, created_at FROM job_executions WHERE status = 'RUNNING' ORDER BY created_at DESC;"
```
