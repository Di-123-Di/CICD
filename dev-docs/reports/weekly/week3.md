# Week 3

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[Architecture] Update high-level design and optimize GitHub Actions based on feedback](https://github.com/CS7580-SEA-2025/tb-cicd/issues/27) | M | @linmengl28 |
| [[YAML] Refactor YAML structure and improve error reporting based on feedback](https://github.com/CS7580-SEA-2025/tb-cicd/issues/28) | M | @Di-123-Di |
| [[CLI] Implement run command with HTTP client integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/29) | M | @@linmengl28 |
| [[Service] Create Pipeline Service with execution orchestration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/30) | L | @linmengl28 |
| [[Service] Create Job Executor Service with Docker support](https://github.com/CS7580-SEA-2025/tb-cicd/issues/31) | L | @Di-123-Di |
| [[Common] Create complete data models and DTOs](https://github.com/CS7580-SEA-2025/tb-cicd/issues/32) | S | @linmengl28 |
| [[Demo] Prepare end-to-end demo and Sprint 3 weekly report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/34) | M | @Di-123-Di |


## Carry over tasks

*No carry over tasks for Week 3*


## What worked this week?

1. **Monitoring Docker logs during integration** – When first integrating code from both team members, Docker containers started but jobs weren't executing. Checking Docker logs immediately revealed the issue, highlighting the importance of log monitoring during integration.

2. **Testing with real-world projects** – Using actual projects (like the ski-resort-pipeline.yaml) to generate and test pipeline configurations helped uncover issues that wouldn't appear in synthetic test cases, leading to more robust error handling.

3. **Focus on demo readiness** – Creating a simplified pipeline configuration for demonstration purposes helped ensure a smooth presentation without sacrificing functionality, reducing demo runtime from 10 minutes to 2-3 minutes.

## What did not work this week?

1. **Pipeline Service JaCoCo report generation** – Unable to generate JaCoCo reports for cicd-pipeline-service due to @WebMvcTest limitations with Spring Boot test slicing. The test framework doesn't load all classes, preventing the Jacoco agent from generating execution data. May need to restructure tests or accept this limitation.
2. **Docker integration test considerations** – Opted not to restore Docker integration tests due to implementation complexity, maintenance overhead, and GitHub Actions runtime costs for CI/CD pipelines.

