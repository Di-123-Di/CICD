#!/bin/bash

# Script to run Bats tests for the TB-CICD project
# This script sets up the environment and runs all Bats tests

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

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
echo -e "${YELLOW}Running Bats tests...${NC}"

# Run all Bats tests
if bats tests/bats/*.bats; then
    echo -e "${GREEN}All Bats tests passed!${NC}"
    exit 0
else
    echo -e "${RED}Some Bats tests failed!${NC}"
    exit 1
fi
