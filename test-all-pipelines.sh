#!/bin/bash

# 测试所有 .pipelines 目录下的 YAML 文件
# 这个脚本会验证所有管道配置文件并显示结果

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
