# Bats Tests for TB-CICD

This directory contains Bats (Bash Automated Testing System) tests for the TB-CICD CLI tool.

## What is Bats?

Bats is a testing framework for command-line tools and shell scripts. It allows us to test the CLI tool in a real environment, simulating how users would actually use it.

## Test Files

- `cli.bats` - Tests for main CLI functionality (help, version, etc.)
- `verify.bats` - Tests for the `verify` command
- `dryrun.bats` - Tests for the `dryrun` command
- `run.bats` - Tests for the `run` command

## Running Tests

### Prerequisites

1. Install Bats:
   ```bash
   # macOS
   brew install bats-core
   
   # Ubuntu/Debian
   apt-get install bats
   
   # Or install from source
   git clone https://github.com/bats-core/bats-core.git
   cd bats-core
   ./install.sh /usr/local
   ```

2. Build the CLI application:
   ```bash
   ./mvnw clean package -pl cicd-cli
   ```

### Running All Tests

```bash
# From the project root
./run-bats-tests.sh
```

### Running Individual Test Files

```bash
# Test CLI functionality
bats tests/bats/cli.bats

# Test verify command
bats tests/bats/verify.bats

# Test dryrun command
bats tests/bats/dryrun.bats

# Test run command
bats tests/bats/run.bats
```

## Test Structure

Each test file follows this structure:

```bash
#!/usr/bin/env bats

# Setup function - runs before each test
setup() {
    # Create test files and directories
}

# Teardown function - runs after each test
teardown() {
    # Clean up test files
}

# Individual tests
@test "test description" {
    run ./cicd command args
    [ "$status" -eq 0 ]
    [[ "$output" == *"expected output"* ]]
}
```

## Test Categories

### CLI Tests (`cli.bats`)
- Help command output
- Version information
- Invalid command handling
- Command-specific help

### Verify Tests (`verify.bats`)
- Valid pipeline verification
- Invalid pipeline error handling
- Circular dependency detection
- Missing file handling
- Verbose and no-color options

### Dryrun Tests (`dryrun.bats`)
- Execution plan generation
- Complex dependency resolution
- Error handling for invalid pipelines
- Command-line options

### Run Tests (`run.bats`)
- Pipeline execution with Pipeline Service integration
- Git validation (branch and commit matching)
- Uncommitted changes detection
- Command-line options (`--name`, `--file`, `--branch`, `--commit`)
- Error handling for various scenarios
- Verbose and no-color options

## Adding New Tests

1. Create a new `.bats` file or add to existing ones
2. Follow the setup/teardown pattern
3. Use descriptive test names with `@test`
4. Use `run` to execute commands
5. Use assertions to verify results

Example:
```bash
@test "new feature should work correctly" {
    run ./cicd new-command test-file.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"expected result"* ]]
}
```

## Troubleshooting

- If tests fail, check that the CLI JAR is built
- Ensure Bats is properly installed
- Check that the `cicd` wrapper script is executable
- Verify test files have correct permissions
