# Week 7

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [Automatic Git Information Detection and Git Clone Injection](https://github.com/CS7580-SEA-2025/tb-cicd/issues/87) | M | @Di-123-Di |
| [[CLI/Backend] Implement status sub-command to query pipeline run status](https://github.com/CS7580-SEA-2025/tb-cicd/issues/88) | M | @Di-123-Di |
| [[Pipeline] Implement parallel job execution within a stage](https://github.com/CS7580-SEA-2025/tb-cicd/issues/89) | M | @Di-123-Di |
| [[CLI] Fix verify subcommand to support directory paths](https://github.com/CS7580-SEA-2025/tb-cicd/issues/90) | M | @linmengl28 |
| [[Testing] End-to-end testing and test coverage verification](https://github.com/CS7580-SEA-2025/tb-cicd/issues/91) | M | @linmengl28 |
| [[Documentation] Update documentation, design doc, and create weekly report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/92) | S | @linmengl28 |
| [[CLI/Backend] Implement asynchronous run command with run number response](https://github.com/CS7580-SEA-2025/tb-cicd/issues/93) | M | @Di-123-Di |

## Carry over tasks

*No carry over tasks for Week 7*

## What worked this week?

1. **Automatic Git Clone Injection** – Implemented automatic injection of git clone commands into job scripts for jobs without volumeMounts configured. This eliminates the need for manual git clone commands in pipeline YAML files and is especially useful for minikube/DinD environments where volume mounts don't work, significantly improving developer experience.

2. **Asynchronous Pipeline Execution** – Successfully implemented asynchronous run command that returns immediately with a run number, allowing users to continue working while pipelines execute in the background. The implementation includes proper error handling for request validation and internal system errors, with appropriate cleanup and user-friendly error messages.

3. **Status Query Command** – Implemented comprehensive status sub-command that supports querying by repository or specific run number. The command displays all stages and steps in execution order with proper status calculation logic for stages based on job statuses (Success, Pending, Failed, Running), providing users with clear visibility into pipeline execution progress.

4. **Parallel Job Execution** – Enhanced the pipeline execution engine to support parallel execution of jobs within the same stage when they have no explicit dependencies on each other. This improvement significantly increases overall pipeline efficiency by utilizing available resources more effectively.



## What did not work this week?

1. **Single Pod Architecture Limitation** – The current implementation still uses a single Pod architecture where the job-executor handles parallel job execution within the application layer. While this approach works for the current requirements, it lacks the benefits of Kubernetes-native job management. The system would benefit from transitioning to a Kubernetes-native approach where each job is managed as a separate Kubernetes Job resource, providing better isolation, resource management, and native monitoring capabilities.

2. **Future Architecture Evolution** – The current job-executor-based parallel execution model, while functional, is not leveraging Kubernetes' native job orchestration capabilities. Moving forward, we plan to evolve the architecture to use Kubernetes-native job management, where each pipeline job would be created as a separate Kubernetes Job resource. This would provide better resource isolation, automatic retry mechanisms, better observability through Kubernetes-native tools, and improved scalability.
