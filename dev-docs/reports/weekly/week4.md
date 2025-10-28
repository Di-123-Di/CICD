# Week 4

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[Storage] Design data model for pipeline execution history](https://github.com/CS7580-SEA-2025/tb-cicd/issues/41) | M | @linmengl28 |
| [[Storage] Implement PostgreSQL-based storage for execution records](https://github.com/CS7580-SEA-2025/tb-cicd/issues/42) | M | @linmengl28 |
| [[Infra] Connect RabbitMQ with Pipeline Service and Job Executor](https://github.com/CS7580-SEA-2025/tb-cicd/issues/44) | M | @Di-123-Di |
| [[Infra] Create RabbitMQ Infrastructure for Job Execution ](https://github.com/CS7580-SEA-2025/tb-cicd/issues/43) | M | @Di-123-Di |
| [[Integration] Connect PostgreSQL Database with Services](https://github.com/CS7580-SEA-2025/tb-cicd/issues/45) | M | @linmengl28 |
| [[Integration] Integrate Complete Workflow with RabbitMQ and Database ](https://github.com/CS7580-SEA-2025/tb-cicd/issues/46) | S | @Di-123-Di |
| [[Testing] Add end-to-end tests for full pipeline execution flow](https://github.com/CS7580-SEA-2025/tb-cicd/issues/47) | M | @Di-123-Di |
| [[Documentation] Update README and create Week 4 weekly report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/48) | S | @linmengl28 |

## Carry over tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[Integration] Integrate Complete Workflow with RabbitMQ and Database](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @Di-123-Di |
| [[Testing] End-to-end tests for complete pipeline execution with RabbitMQ and PostgreSQL integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @Di-123-Di |

## New tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[CLI] Implement Report Command with Database Integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @linmengl28 |
| [[Database] Complete Git Metadata Integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |
| [[Testing] Complete Quality Checks for Beta Release](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |
| [[CLI] Implement Report Command Views and Formatting](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @linmengl28 |
| [[Integration] Complete End-to-End Testing with Report Command](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @linmengl28 |
| [[Documentation] Update Documentation for Beta Release](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @linmengl28 |
| [[Testing] Validate Complete System Integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @Di-123-Di |
| [[Documentation] Create Week 5 Weekly Report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |

## What worked this week?

1. **Database as local service instead of Docker** – Using PostgreSQL as a local service rather than Docker container significantly simplified configuration and debugging. Direct database access made it easier to verify data persistence and troubleshoot connection issues.

2. **Database schema implementation** – Successfully implemented the complete database schema with proper JPA entities, repositories, and migration scripts. The three-tier execution tracking model (Pipeline → Stage → Job) is working correctly.


## What did not work this week?

1. **RabbitMQ Docker implementation complexity** – Adding RabbitMQ as a Docker service proved more challenging than expected. Configuration, networking, and service discovery issues required significant time investment that could have been better spent on core functionality.

2. **Git metadata CLI integration** – While the database layer is ready for Git metadata, the CLI is not yet capturing and passing actual Git information to the Pipeline Service. Currently using hardcoded default values instead of real repository data.


3. **Service integration complexity** – Connecting all microservices (CLI → Pipeline Service → RabbitMQ → Job Executor → Database) requires more time than initially estimated, especially with Docker networking considerations.

## Technical Decisions

1. **Local PostgreSQL over Docker** – Decided to use local PostgreSQL installation for development and testing to reduce complexity and improve debugging capabilities.

2. **Deferred RabbitMQ Docker integration** – Postponed full RabbitMQ Docker integration to focus on core report command functionality and database integration first.

3. **Database-first approach** – Prioritized getting the database layer fully functional before implementing the report command, ensuring data persistence works correctly.

## Next Week Focus

- Complete report command implementation with all query patterns
- Fix Git metadata integration between CLI and Pipeline Service  
- Ensure all quality checks pass for beta release readiness
- Complete end-to-end testing of the full system
- Prepare comprehensive documentation for beta release
