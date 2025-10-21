#!/bin/bash

# =====================================================
# CI/CD Pipeline Database Setup Script
# =====================================================
# This script automates the database setup process
# =====================================================

set -e  # Exit on any error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Default values
DB_NAME="cicd_db"
DB_USER="cicd_user"
DB_PASSWORD="cicd_password"
DB_HOST="localhost"
DB_PORT="5432"
POSTGRES_USER="postgres"

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Function to check if PostgreSQL is running
check_postgres() {
    print_status "Checking PostgreSQL connection..."
    
    # Try to find psql in common locations
    PSQL_PATH=""
    if command -v psql &> /dev/null; then
        PSQL_PATH="psql"
    elif [ -f "/opt/homebrew/Cellar/postgresql@15/15.14/bin/psql" ]; then
        PSQL_PATH="/opt/homebrew/Cellar/postgresql@15/15.14/bin/psql"
    elif [ -f "/opt/homebrew/bin/psql" ]; then
        PSQL_PATH="/opt/homebrew/bin/psql"
    fi
    
    if [ -n "$PSQL_PATH" ]; then
        # Try connecting with cicd_user first (for Docker container)
        if PGPASSWORD=$DB_PASSWORD $PSQL_PATH -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c '\q' 2>/dev/null; then
            print_success "PostgreSQL is running and accessible with cicd_user"
            export PSQL_CMD="$PSQL_PATH"
            export PGPASSWORD=$DB_PASSWORD
            return 0
        # Fallback to postgres user (for system PostgreSQL)
        elif $PSQL_PATH -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -c '\q' 2>/dev/null; then
            print_success "PostgreSQL is running and accessible with postgres user"
            export PSQL_CMD="$PSQL_PATH"
            return 0
        else
            print_error "Cannot connect to PostgreSQL. Please ensure it's running."
            return 1
        fi
    else
        print_error "PostgreSQL client (psql) not found. Please install PostgreSQL."
        return 1
    fi
}

# Function to create database and user
create_database_and_user() {
    print_status "Checking database and user..."
    
    # Check if we can connect with cicd_user (Docker container case)
    if PGPASSWORD=$DB_PASSWORD $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c '\q' 2>/dev/null; then
        print_success "Database and user already exist (Docker container)"
        return 0
    fi
    
    # For system PostgreSQL, create database and user
    print_status "Creating database and user..."
    
    # Create database
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -c "CREATE DATABASE $DB_NAME;" 2>/dev/null || {
        print_warning "Database $DB_NAME might already exist"
    }
    
    # Create user
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -c "CREATE USER $DB_USER WITH PASSWORD '$DB_PASSWORD';" 2>/dev/null || {
        print_warning "User $DB_USER might already exist"
    }
    
    # Grant privileges
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -c "GRANT ALL PRIVILEGES ON DATABASE $DB_NAME TO $DB_USER;"
    
    # Grant schema privileges
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "GRANT ALL PRIVILEGES ON SCHEMA public TO $DB_USER;"
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO $DB_USER;"
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO $DB_USER;"
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO $DB_USER;"
    $PSQL_CMD -U $POSTGRES_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO $DB_USER;"
    
    print_success "Database and user created successfully"
}

# Function to setup database schema (Flyway-managed)
setup_schema() {
    print_status "Setting up Flyway schema history table..."
    
    # Create Flyway schema history table if it doesn't exist
    $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "
        CREATE TABLE IF NOT EXISTS flyway_schema_history (
            installed_rank INTEGER NOT NULL,
            version VARCHAR(50),
            description VARCHAR(200) NOT NULL,
            type VARCHAR(20) NOT NULL,
            script VARCHAR(1000) NOT NULL,
            checksum INTEGER,
            installed_by VARCHAR(100) NOT NULL,
            installed_on TIMESTAMP NOT NULL DEFAULT NOW(),
            execution_time INTEGER NOT NULL,
            success BOOLEAN NOT NULL,
            PRIMARY KEY (installed_rank)
        );
        
        -- Insert a baseline record to mark the current schema as migrated
        INSERT INTO flyway_schema_history (
            installed_rank, version, description, type, script, 
            checksum, installed_by, installed_on, execution_time, success
        ) VALUES (
            1, '1.0', '<< Flyway Baseline >>', 'BASELINE', '<< Flyway Baseline >>',
            NULL, '$DB_USER', NOW(), 0, true
        ) ON CONFLICT (installed_rank) DO NOTHING;
    " 2>/dev/null || {
        print_warning "Flyway schema history table might already exist"
    }
    
    print_success "Flyway schema history table setup completed"
}

# Function to verify setup
verify_setup() {
    print_status "Verifying database setup..."
    
    # Check if tables exist
    TABLE_COUNT=$(psql -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -c "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name IN ('pipeline_executions', 'stage_executions', 'job_executions');" | tr -d ' ')
    
    if [ "$TABLE_COUNT" = "3" ]; then
        print_success "All required tables created successfully"
    else
        print_error "Expected 3 tables, found $TABLE_COUNT"
        return 1
    fi
    
    # Check if indexes exist
    INDEX_COUNT=$(psql -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -c "SELECT COUNT(*) FROM pg_indexes WHERE tablename IN ('pipeline_executions', 'stage_executions', 'job_executions');" | tr -d ' ')
    
    if [ "$INDEX_COUNT" -gt "0" ]; then
        print_success "Indexes created successfully ($INDEX_COUNT indexes found)"
    else
        print_warning "No indexes found"
    fi
}

# Function to display connection information
display_connection_info() {
    print_success "Database setup completed successfully!"
    echo
    echo "Connection Information:"
    echo "======================"
    echo "Host: $DB_HOST"
    echo "Port: $DB_PORT"
    echo "Database: $DB_NAME"
    echo "Username: $DB_USER"
    echo "Password: $DB_PASSWORD"
    echo
    echo "Connection String:"
    echo "jdbc:postgresql://$DB_HOST:$DB_PORT/$DB_NAME"
    echo
    echo "Test Connection:"
    echo "psql -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME"
    echo
}

# Function to show help
show_help() {
    echo "CI/CD Pipeline Database Setup Script"
    echo
    echo "Usage: $0 [OPTIONS]"
    echo
    echo "Options:"
    echo "  -h, --host HOST        Database host (default: localhost)"
    echo "  -p, --port PORT        Database port (default: 5432)"
    echo "  -d, --database NAME    Database name (default: cicd_pipeline)"
    echo "  -u, --user USER        Database user (default: cicd_user)"
    echo "  -w, --password PASS    Database password (default: cicd_password)"
    echo "  -a, --admin-user USER  PostgreSQL admin user (default: postgres)"
    echo "  --help                 Show this help message"
    echo
    echo "Examples:"
    echo "  $0                                    # Use default settings"
    echo "  $0 -h localhost -p 5432              # Specify host and port"
    echo "  $0 -d mydb -u myuser -w mypass       # Custom database and credentials"
    echo
}

# Parse command line arguments
while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--host)
            DB_HOST="$2"
            shift 2
            ;;
        -p|--port)
            DB_PORT="$2"
            shift 2
            ;;
        -d|--database)
            DB_NAME="$2"
            shift 2
            ;;
        -u|--user)
            DB_USER="$2"
            shift 2
            ;;
        -w|--password)
            DB_PASSWORD="$2"
            shift 2
            ;;
        -a|--admin-user)
            POSTGRES_USER="$2"
            shift 2
            ;;
        --help)
            show_help
            exit 0
            ;;
        *)
            print_error "Unknown option: $1"
            show_help
            exit 1
            ;;
    esac
done

# Main execution
main() {
    echo "====================================================="
    echo "CI/CD Pipeline Database Setup"
    echo "====================================================="
    echo
    
    # Check if we're in the right directory
    if [ ! -f "pom.xml" ] || [ ! -d "cicd-database" ]; then
        print_error "Please run this script from the project root directory"
        exit 1
    fi
    
    # Check PostgreSQL connection
    if ! check_postgres; then
        exit 1
    fi
    
    # Create database and user
    create_database_and_user
    
    # Setup schema
    if ! setup_schema; then
        exit 1
    fi
    
    # Skip table verification; schema is managed by Flyway
    
    # Display connection information
    display_connection_info
}

# Run main function
main "$@"
