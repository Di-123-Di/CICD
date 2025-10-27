#!/bin/bash

# Script to run Bats unit tests for the TB-CICD project
# This script runs only the unit tests (CLI, verify, dryrun)
# For integration tests (run and report commands require services):
# 1. Start services (see GETTING_STARTED.md)
# 2. Run: bats tests/bats/run.bats
# 3. Run: bats tests/bats/report.bats

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}========================================${NC}"
echo -e "${BLUE}BATS Unit Tests Runner${NC}"
echo -e "${BLUE}========================================${NC}"
echo ""

echo -e "${YELLOW}Setting up Bats test environment...${NC}"

# Check if Bats is installed
if ! command -v bats >/dev/null 2>&1; then
    echo -e "${RED}Error: Bats is not installed. Please install it first:${NC}"
    echo "  macOS: brew install bats-core"
    echo "  Ubuntu/Debian: apt-get install bats"
    echo "  Or install from source: https://github.com/bats-core/bats-core"
    exit 1
fi

# Check if the CLI is built
if [ ! -f "cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar" ]; then
    echo -e "${YELLOW}Building CLI application...${NC}"
    ./mvnw clean package -pl cicd-cli -q
fi

# Check if the cicd wrapper script exists and is executable
if [ ! -f "cicd" ] || [ ! -x "cicd" ]; then
    echo -e "${RED}Error: cicd wrapper script not found or not executable.${NC}"
    echo "Please ensure the cicd script exists and has execute permissions."
    exit 1
fi

echo -e "${GREEN}Environment setup complete${NC}"
echo ""
echo -e "${YELLOW}Running BATS unit tests (cli, verify, dryrun)...${NC}"
echo -e "${YELLOW}Note: Skipping 'run' and 'report' command tests (require services)${NC}"
echo ""

# Run only unit test files (exclude run.bats and report.bats which require services)
if bats tests/bats/cli.bats tests/bats/verify.bats tests/bats/dryrun.bats; then
    echo ""
    echo -e "${GREEN}========================================${NC}"
    echo -e "${GREEN}All unit tests passed! ✓${NC}"
    echo -e "${GREEN}========================================${NC}"
    echo ""
    echo -e "${BLUE}For integration tests (run.bats and report.bats):${NC}"
    echo -e "  Start services first: Pipeline Service and Job Executor Service${NC}"
    echo -e "  Then run: ${YELLOW}bats tests/bats/run.bats${NC} or ${YELLOW}bats tests/bats/report.bats${NC}"
    echo ""
    exit 0
else
    echo ""
    echo -e "${RED}========================================${NC}"
    echo -e "${RED}Some unit tests failed! ✗${NC}"
    echo -e "${RED}========================================${NC}"
    exit 1
fi
