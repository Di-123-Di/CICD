# PostgreSQL Local Installation Guide

This guide helps you install and configure PostgreSQL locally instead of using Docker.

## Prerequisites

- macOS with Homebrew installed

## Installation Steps

### 1. Install PostgreSQL

```bash
# Install PostgreSQL 15
brew install postgresql@15

# Link PostgreSQL to make it available system-wide
brew link postgresql@15

# Add PostgreSQL to your PATH (add to ~/.zshrc or ~/.bash_profile)
echo 'export PATH="/opt/homebrew/opt/postgresql@15/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

### 2. Start PostgreSQL Service

```bash
# Start PostgreSQL service
brew services start postgresql@15

# Verify PostgreSQL is running
brew services list | grep postgresql
```

### 3. Create Database and User

```bash
# Connect to PostgreSQL as superuser
psql postgres

# Create database and user (run these commands in psql)
CREATE DATABASE cicd_db;
CREATE USER cicd_user WITH PASSWORD 'cicd_password';
GRANT ALL PRIVILEGES ON DATABASE cicd_db TO cicd_user;
\q
```

### 4. Update Environment Variables

Make sure your `.env` file has the correct database connection settings:

```bash
# Database Connection Settings
DB_HOST=localhost
DB_PORT=5432  # Default PostgreSQL port
DB_NAME=cicd_db
DB_USER=cicd_user
DB_PASSWORD=cicd_password
DB_URL=jdbc:postgresql://localhost:5432/cicd_db
```

### 5. Run Database Setup

```bash
# Run the database setup script
./setup-database.sh
```

## Verification

```bash
# Test database connection
psql -U cicd_user -d cicd_db -c "SELECT 1;"

# Check if tables exist
psql -U cicd_user -d cicd_db -c "\dt"
```

## Service Management

```bash
# Start PostgreSQL
brew services start postgresql@15

# Stop PostgreSQL
brew services stop postgresql@15

# Restart PostgreSQL
brew services restart postgresql@15

# Check status
brew services list | grep postgresql
```

## Data Persistence

With local PostgreSQL installation:
- ✅ Data persists across system reboots
- ✅ Data persists across Docker container restarts
- ✅ No risk of data loss from container destruction
- ✅ Better performance (no Docker overhead)

## Troubleshooting

### Connection Issues

```bash
# Check if PostgreSQL is running
brew services list | grep postgresql

# Check PostgreSQL logs
tail -f /opt/homebrew/var/log/postgresql@15.log

# Test connection
psql -U cicd_user -d cicd_db
```

### Port Conflicts

If port 5432 is already in use:

```bash
# Check what's using port 5432
lsof -i :5432

# Update your .env file to use a different port
DB_PORT=5432
```

## Benefits of Local Installation

1. **Data Persistence**: Data survives system restarts and Docker operations
2. **Performance**: No Docker overhead
3. **Simplicity**: Direct access to PostgreSQL tools
4. **Reliability**: No container lifecycle issues
5. **Development**: Easier debugging and monitoring
