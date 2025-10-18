# CI/CD Pipeline Database Setup Guide

This comprehensive guide explains how to download, install, configure, and set up the PostgreSQL database for the CI/CD Pipeline system.

> **Note**: For database schema details and module usage, see [cicd-database/README.md](cicd-database/README.md)

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [PostgreSQL Installation](#postgresql-installation)
3. [Database Setup](#database-setup)
4. [Application Configuration](#application-configuration)
5. [Verification](#verification)
6. [SQL Query Examples](#sql-query-examples)
7. [Troubleshooting](#troubleshooting)

## Prerequisites

- Operating System: macOS, Linux, or Windows
- Java 17 or higher
- Maven 3.6 or higher
- PostgreSQL 12 or higher

## PostgreSQL Installation

### macOS (using Homebrew)

```bash
# Install PostgreSQL
brew install postgresql

# Start PostgreSQL service
brew services start postgresql

# Verify installation
psql --version
```

### Ubuntu/Debian

```bash
# Update package list
sudo apt update

# Install PostgreSQL
sudo apt install postgresql postgresql-contrib

# Start PostgreSQL service
sudo systemctl start postgresql
sudo systemctl enable postgresql

# Verify installation
psql --version
```

### Windows

1. Download PostgreSQL from [https://www.postgresql.org/download/windows/](https://www.postgresql.org/download/windows/)
2. Run the installer and follow the setup wizard
3. Remember the password you set for the `postgres` user
4. PostgreSQL will start automatically as a Windows service


## Database Setup

### Quick Setup (Recommended)

Use the automated setup script to create everything:

```bash
# Run the complete setup script
./setup-database.sh

# This will:
# - Create database: cicd_pipeline
# - Create user: cicd_user with password: cicd_password
# - Grant all privileges
# - Create all tables and indexes
```

### Manual Setup

If you prefer to set up manually:

### Step 1: Create Database and User

**First, you must create the database and user before creating tables:**

```sql
-- Connect as postgres superuser
psql -U postgres

-- Create the database
CREATE DATABASE cicd_pipeline;

-- Create the user
CREATE USER cicd_user WITH PASSWORD 'cicd_password';

-- Grant privileges
GRANT ALL PRIVILEGES ON DATABASE cicd_pipeline TO cicd_user;

-- Connect to the new database
\c cicd_pipeline

-- Grant schema privileges
GRANT ALL PRIVILEGES ON SCHEMA public TO cicd_user;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO cicd_user;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO cicd_user;

-- Set default privileges for future objects
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO cicd_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO cicd_user;

-- Exit psql
\q
```

### Step 2: Create Tables

**Now you can create the tables using one of these methods:**

#### Option A: Use the Complete Setup Script (Recommended)

The project includes a comprehensive setup script that drops all existing tables and recreates them:

```bash
# Navigate to the project directory
cd /path/to/tb-cicd

# Run the setup script
psql -U cicd_user -d cicd_pipeline -f cicd-database/setup-database.sql
```

#### Option B: Use Flyway Migrations (Recommended for Production)

The application uses Flyway for database migrations, which is the recommended approach:

```bash
# Build the project (this will run migrations automatically)
mvn clean package

# Or run migrations manually with database credentials
mvn flyway:migrate -pl cicd-database -Dflyway.url=jdbc:postgresql://localhost:5432/cicd_pipeline -Dflyway.user=cicd_user -Dflyway.password=cicd_password

# Or set environment variables and run without parameters
export FLYWAY_URL=jdbc:postgresql://localhost:5432/cicd_pipeline
export FLYWAY_USER=cicd_user
export FLYWAY_PASSWORD=cicd_password
mvn flyway:migrate -pl cicd-database
```

#### Option C: Manual Table Creation

If you prefer to create tables manually, you can run the individual migration scripts:

```bash
# Run migrations in order
psql -U cicd_user -d cicd_pipeline -f cicd-database/src/main/resources/db/migration/V1__Create_pipeline_executions_table.sql
psql -U cicd_user -d cicd_pipeline -f cicd-database/src/main/resources/db/migration/V2__Create_stage_executions_table.sql
psql -U cicd_user -d cicd_pipeline -f cicd-database/src/main/resources/db/migration/V3__Create_job_executions_table.sql
psql -U cicd_user -d cicd_pipeline -f cicd-database/src/main/resources/db/migration/V4__Add_job_id_to_job_executions.sql
```

## Application Configuration

### 1. Database Connection Settings

The database connection settings are configured using environment variables for security:

**File: `cicd-job-executor-service/src/main/resources/application-database.yml`**
```yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
```

**Security Note**: The configuration requires environment variables to be set. No default values are exposed in the configuration file. This applies to both development and production environments.

### 2. Set Environment Variables

Now you can set environment variables for the application:

#### Option A: Using .env file (Recommended)

1. Copy the example environment file:
```bash
cp env.example .env
```

2. Edit `.env` with your actual values:
```bash
# Database Connection Settings
DB_HOST=localhost
DB_PORT=5432
DB_NAME=cicd_pipeline
DB_USER=cicd_user
DB_PASSWORD=cicd_password
DB_URL=jdbc:postgresql://localhost:5432/cicd_pipeline
```

3. Load environment variables:
```bash
# Load .env file (if using a tool like dotenv)
source .env

# Or set them manually
export DB_URL=jdbc:postgresql://localhost:5432/cicd_pipeline
export DB_USERNAME=cicd_user
export DB_PASSWORD=cicd_password
```

#### Option B: Direct Environment Variables

```bash
# Set environment variables directly
export DB_URL=jdbc:postgresql://localhost:5432/cicd_pipeline
export DB_USERNAME=cicd_user
export DB_PASSWORD=cicd_password
```

#### Option C: Using Configuration Files

The application requires environment variables to be set:

```yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
```


### 3. Verification

#### Option A: Comprehensive Test (Recommended)

Use the automated test script to verify everything is working:

```bash
# Run comprehensive database test with cleanup
./test-database.sh --cleanup

# This will test:
# - Database connection
# - Table existence and accessibility
# - Data insertion and retrieval
# - Status updates
# - Clean up test data automatically
```

#### Option B: Manual Verification

If you prefer to verify manually:

##### 1. Test Database Connection

```bash
# Test connection
psql -U cicd_user -d cicd_pipeline -c "SELECT version();"
```

##### 2. Verify Tables

```sql
-- Connect to database
psql -U cicd_user -d cicd_pipeline

-- List all tables
\dt

-- Check table structure
\d pipeline_executions
\d stage_executions
\d job_executions

-- Note: All status columns accept: PENDING, RUNNING, SUCCESS, FAILED
-- Pipeline API also uses READY_FOR_DOCKER (API-only, not stored in database)

-- Check indexes
\di

-- Exit
\q
```

## SQL Query Examples

Here are some useful SQL queries to explore and work with the CI/CD Pipeline database:

### Basic Data Exploration

#### 1. View All Pipeline Executions
```sql
-- Get all pipeline executions (limit to 10 for readability)
SELECT * FROM pipeline_executions LIMIT 10;

-- Get recent pipeline executions
SELECT id, pipeline_name, status, start_time, end_time, run_no 
FROM pipeline_executions 
ORDER BY created_at DESC 
LIMIT 10;
```

#### 2. View Stage Executions
```sql
-- Get all stage executions
SELECT * FROM stage_executions LIMIT 10;

-- Get stage executions for a specific pipeline
SELECT se.*, pe.pipeline_name, pe.git_hash, pe.git_branch
FROM stage_executions se
JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
WHERE pe.pipeline_name = 'your-pipeline-name'
ORDER BY se.created_at DESC;
```

#### 3. View Job Executions
```sql
-- Get all job executions
SELECT * FROM job_executions LIMIT 10;

-- Get job executions with stage and pipeline info
SELECT je.*, se.stage_name, pe.pipeline_name, pe.git_hash
FROM job_executions je
JOIN stage_executions se ON je.stage_execution_id = se.id
JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
ORDER BY je.created_at DESC
LIMIT 10;
```

### Status Analysis

#### 4. Pipeline Status Summary
```sql
-- Count pipelines by status
SELECT status, COUNT(*) as count
FROM pipeline_executions
GROUP BY status
ORDER BY count DESC;

-- Note: Valid status values are: PENDING, RUNNING, SUCCESS, FAILED

-- Pipeline execution trends over time
SELECT 
    DATE(created_at) as date,
    status,
    COUNT(*) as count
FROM pipeline_executions
WHERE created_at >= CURRENT_DATE - INTERVAL '7 days'
GROUP BY DATE(created_at), status
ORDER BY date DESC, status;
```

#### 5. Stage Status Analysis
```sql
-- Stage execution status summary
SELECT 
    stage_name,
    status,
    COUNT(*) as count
FROM stage_executions
GROUP BY stage_name, status
ORDER BY stage_name, status;

-- Failed stages with pipeline context
SELECT 
    pe.pipeline_name,
    se.stage_name,
    se.status,
    se.start_time,
    se.end_time
FROM stage_executions se
JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
WHERE se.status = 'FAILED'
ORDER BY se.created_at DESC;
```

#### 6. Job Status Analysis
```sql
-- Job execution status summary
SELECT 
    job_name,
    status,
    COUNT(*) as count
FROM job_executions
GROUP BY job_name, status
ORDER BY job_name, status;

-- Longest running jobs
SELECT 
    job_id,
    job_name,
    status,
    start_time,
    end_time,
    EXTRACT(EPOCH FROM (end_time - start_time)) as duration_seconds
FROM job_executions
WHERE end_time IS NOT NULL
ORDER BY duration_seconds DESC
LIMIT 10;
```

### Performance and Monitoring

#### 7. Execution Time Analysis
```sql
-- Average execution times by pipeline
SELECT 
    pipeline_name,
    COUNT(*) as total_runs,
    AVG(EXTRACT(EPOCH FROM (end_time - start_time))) as avg_duration_seconds,
    MIN(EXTRACT(EPOCH FROM (end_time - start_time))) as min_duration_seconds,
    MAX(EXTRACT(EPOCH FROM (end_time - start_time))) as max_duration_seconds
FROM pipeline_executions
WHERE end_time IS NOT NULL
GROUP BY pipeline_name
ORDER BY avg_duration_seconds DESC;

-- Recent execution performance
SELECT 
    pipeline_name,
    run_no,
    status,
    start_time,
    end_time,
    EXTRACT(EPOCH FROM (end_time - start_time)) as duration_seconds
FROM pipeline_executions
WHERE created_at >= CURRENT_DATE - INTERVAL '1 day'
ORDER BY created_at DESC;
```

#### 8. Error Analysis
```sql
-- Failed executions with details
SELECT 
    pe.pipeline_name,
    pe.run_no,
    pe.status as pipeline_status,
    se.stage_name,
    se.status as stage_status,
    je.job_name,
    je.status as job_status,
    pe.created_at
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
LEFT JOIN job_executions je ON se.id = je.stage_execution_id
WHERE pe.status = 'FAILED' OR se.status = 'FAILED' OR je.status = 'FAILED'
ORDER BY pe.created_at DESC
LIMIT 20;
```

### Data Management

#### 9. Cleanup Queries
```sql
-- Delete old completed executions (older than 30 days)
DELETE FROM job_executions 
WHERE stage_execution_id IN (
    SELECT se.id FROM stage_executions se
    JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
    WHERE pe.status IN ('SUCCESS', 'FAILED') 
    AND pe.created_at < CURRENT_DATE - INTERVAL '30 days'
);

-- Count records before cleanup
SELECT 
    'pipeline_executions' as table_name,
    COUNT(*) as count
FROM pipeline_executions
UNION ALL
SELECT 
    'stage_executions' as table_name,
    COUNT(*) as count
FROM stage_executions
UNION ALL
SELECT 
    'job_executions' as table_name,
    COUNT(*) as count
FROM job_executions;
```

#### 10. Database Health Check
```sql
-- Check database health and statistics
SELECT 
    schemaname,
    tablename,
    n_tup_ins as inserts,
    n_tup_upd as updates,
    n_tup_del as deletes,
    n_live_tup as live_tuples,
    n_dead_tup as dead_tuples
FROM pg_stat_user_tables
WHERE schemaname = 'public'
ORDER BY tablename;

-- Check table sizes
SELECT 
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) as size
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;
```

### Advanced Queries

#### 11. Complete Execution Chain
```sql
-- Get complete execution chain for a specific pipeline run
SELECT 
    pe.pipeline_name,
    pe.run_no,
    pe.status as pipeline_status,
    se.stage_name,
    se.status as stage_status,
    je.job_name,
    je.job_id,
    je.status as job_status,
    je.start_time as job_start,
    je.end_time as job_end
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
LEFT JOIN job_executions je ON se.id = je.stage_execution_id
WHERE pe.pipeline_name = 'your-pipeline-name'
AND pe.run_no = 1
ORDER BY se.created_at, je.created_at;
```

#### 12. Git Information Analysis
```sql
-- Analyze by Git branch
SELECT 
    git_branch,
    COUNT(*) as pipeline_count,
    COUNT(CASE WHEN status = 'SUCCESS' THEN 1 END) as success_count,
    COUNT(CASE WHEN status = 'FAILED' THEN 1 END) as failed_count,
    ROUND(COUNT(CASE WHEN status = 'SUCCESS' THEN 1 END) * 100.0 / COUNT(*), 2) as success_rate
FROM pipeline_executions
GROUP BY git_branch
ORDER BY pipeline_count DESC;

-- Recent Git commits
SELECT 
    git_hash,
    git_branch,
    pipeline_name,
    status,
    created_at
FROM pipeline_executions
WHERE created_at >= CURRENT_DATE - INTERVAL '7 days'
ORDER BY created_at DESC
LIMIT 20;
```

### Quick Reference Commands

```sql
-- Connect to database
psql -U cicd_user -d cicd_pipeline

-- List all tables
\dt

-- Describe table structure
\d pipeline_executions
\d stage_executions
\d job_executions

-- Show table indexes
\di

-- Show table constraints
\d+ pipeline_executions

-- Exit psql
\q
```

## Troubleshooting

### Common Issues

#### 1. Connection Refused

**Error:** `Connection to localhost:5432 refused`

**Solutions:**
- Ensure PostgreSQL is running: `brew services start postgresql` (macOS) or `sudo systemctl start postgresql` (Linux)
- Check if PostgreSQL is listening on port 5432: `netstat -an | grep 5432`
- Verify firewall settings

#### 2. Authentication Failed

**Error:** `FATAL: password authentication failed for user "cicd_user"`

**Solutions:**
- Verify username and password are correct
- Check PostgreSQL authentication configuration in `pg_hba.conf`
- Ensure user has proper privileges

#### 3. Database Does Not Exist

**Error:** `FATAL: database "cicd_pipeline" does not exist`

**Solutions:**
- Create the database: `createdb -U postgres cicd_pipeline`
- Grant privileges to the user: `GRANT ALL PRIVILEGES ON DATABASE cicd_pipeline TO cicd_user;`

#### 4. Permission Denied

**Error:** `ERROR: permission denied for table pipeline_executions`

**Solutions:**
- Grant table privileges: `GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO cicd_user;`
- Grant sequence privileges: `GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO cicd_user;`

#### 5. Flyway Migration Errors

**Error:** `Flyway migration failed`

**Solutions:**
- Check database connection settings
- Ensure user has CREATE privileges
- Check for existing tables that might conflict
- Use the setup script to reset the database: `psql -U cicd_user -d cicd_pipeline -f cicd-database/setup-database.sql`

### Logs and Debugging

#### Enable Debug Logging

Add to your application configuration:

```yaml
logging:
  level:
    com.company.cicd.database: DEBUG
    org.springframework.jdbc: DEBUG
    org.hibernate.SQL: DEBUG
    org.flywaydb: DEBUG
```

#### Check PostgreSQL Logs

```bash
# macOS (Homebrew)
tail -f /usr/local/var/log/postgres.log

# Linux
tail -f /var/log/postgresql/postgresql-*.log
```

### Performance Tuning

#### PostgreSQL Configuration

For production environments, consider these settings in `postgresql.conf`:

```ini
# Memory settings
shared_buffers = 256MB
effective_cache_size = 1GB
work_mem = 4MB

# Connection settings
max_connections = 100

# Logging
log_statement = 'all'
log_duration = on
```

#### Application Configuration

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 10
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
```

## Security Considerations

### 1. Configuration Security

**Never commit sensitive data to version control:**

- ✅ Use environment variables for passwords
- ✅ Use `.env` files (add to `.gitignore`)
- ❌ Never hardcode passwords in YAML files
- ❌ Never commit `.env` files

**Configuration files provided:**
- `env.example` - Template for environment variables
- `application-database-template.yml` - Template for YAML configuration
- `application-database.yml` - Main config (requires environment variables)

### 2. Change Default Passwords

Always change the default passwords in production:

```sql
-- Change user password
ALTER USER cicd_user WITH PASSWORD 'your_secure_password_here';
```

### 3. Environment Variable Security

```bash
# Good: Use environment variables
export DB_PASSWORD=your_secure_password_here

# Bad: Hardcoded in files
password: cicd_password
```

### 4. Network Security

- Use SSL connections in production
- Restrict database access to application servers only
- Use connection pooling
- Implement proper firewall rules

### 5. Regular Backups

```bash
# Create backup
pg_dump -U cicd_user -d cicd_pipeline > cicd_backup_$(date +%Y%m%d_%H%M%S).sql

# Restore backup
psql -U cicd_user -d cicd_pipeline < cicd_backup_20231201_120000.sql
```

## Support

If you encounter issues not covered in this guide:

1. Check the application logs for detailed error messages
2. Verify database connectivity and permissions
3. Ensure all required dependencies are installed
4. Check the project's GitHub issues for known problems

For additional help, refer to:
- [PostgreSQL Documentation](https://www.postgresql.org/docs/)
- [Spring Boot Database Configuration](https://docs.spring.io/spring-boot/docs/current/reference/html/spring-boot-features.html#boot-features-sql)
- [Flyway Documentation](https://flywaydb.org/documentation/)
