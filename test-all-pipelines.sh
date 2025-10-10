#!/bin/bash

# Test all YAML files in .pipelines directory
# This script validates all pipeline configuration files and displays results

echo "=== CI/CD Pipeline Validation Test Suite ==="
echo ""

# 1. Valid file
echo "=== 1. Valid file ==="
cicd verify .pipelines/valid-pipeline.yaml
echo ""

# 2. Cycle detection
echo "=== 2. Cycle detection ==="
cicd verify .pipelines/cycle-dependency.yaml
echo ""

# 3. Type mismatch
echo "=== 3. Type mismatch ==="
cicd verify .pipelines/type-mismatch.yaml
echo ""

# 4. Duplicate names
echo "=== 4. Duplicate names ==="
cicd verify .pipelines/duplicate-names.yaml
echo ""

# 5. Missing reference
echo "=== 5. Missing reference ==="
cicd verify .pipelines/missing-reference.yaml
echo ""

# 6. Invalid pipeline (multiple errors)
echo "=== 6. Invalid pipeline (multiple errors) ==="
cicd verify .pipelines/invalid-pipeline.yaml
echo ""

# 7. Test dryrun
echo "=== 7. Test dryrun ==="
cicd verify .pipelines/test-dryrun.yaml
echo ""

# 8. Dryrun example
echo "=== 8. Dryrun example ==="
cicd dryrun .pipelines/valid-pipeline.yaml
echo ""

echo "=== All tests completed ==="
