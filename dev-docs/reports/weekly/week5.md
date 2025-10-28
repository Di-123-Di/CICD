# Week 5

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[CLI] Implement Report Command with Database Integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/55) | M | @linmengl28 |
| [[Database] Complete Git Metadata Integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/56) | S | @Di-123-Di |
| [[Testing] Complete Quality Checks for Beta Release](https://github.com/CS7580-SEA-2025/tb-cicd/issues/57) | S | @Di-123-Di |
| [[CLI] Implement Report Command Views and Formatting](https://github.com/CS7580-SEA-2025/tb-cicd/issues/58) | M | @linmengl28 |
| [[Integration] Complete End-to-End Testing with Report Command](https://github.com/CS7580-SEA-2025/tb-cicd/issues/59) | M | @linmengl28 |
| [[Documentation] Update Documentation for Beta Release](https://github.com/CS7580-SEA-2025/tb-cicd/issues/60) | S | @linmengl28 |
| [[Testing] Validate Complete System Integration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/61) | M | @Di-123-Di |
| [[Documentation] Create Week 5 Weekly Report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/62) | S | @Di-123-Di |

## Carry over tasks

*No carry over tasks for Week 5*


## What worked this week?

1. **Report Command Implementation and Git Data Integration** – Successfully implemented the report command functionality with comprehensive database integration, enabling users to query pipeline execution history and generate detailed reports. Git metadata integration was completed, allowing the system to capture and store repository information (branch, commit hash, author) for each pipeline execution, making the system ready for beta release.

2. **GitHub Workflow Optimization** – Updated and refined GitHub Actions workflows for both PR validation and main branch validation. These improvements significantly enhanced our CI/CD pipeline's ability to catch issues early in the development process, including code quality checks, test coverage validation, etc.

3. **Documentation Restructuring and Enhancement** – Comprehensively restructured the project documentation to improve clarity and accessibility. Created detailed installation guides, troubleshooting documentation, and user guides that make the system more approachable for new users. The documentation now provides clear step-by-step instructions and covers common use cases.

4. **Virtual Machine Testing and User Experience Validation** – Installed and thoroughly tested the entire CI/CD project on a virtual machine to simulate a fresh user environment. This testing approach helped identify potential installation issues, configuration problems, and usability concerns that might not be apparent during development, ensuring a smoother experience for new users.

## What did not work this week?

1. **UTM Virtual Machine Complexity** – The UTM (Universal Type Machine) virtual machine environment proved less user-friendly than expected, requiring significant time investment to understand its configuration and networking setup. Additionally, we discovered that successful local development doesn't guarantee compatibility in the VM environment, as differences in system configurations, network settings, and resource allocation can cause unexpected issues that weren't apparent during local testing. 

2. **Parallel Development Conflict Management** – Managing code conflicts while both team members worked on different features simultaneously proved challenging. While GitHub's merge conflict detection worked for obvious conflicts, subtle logical inconsistencies in code and documentation integration were not automatically flagged. This highlighted the need for more frequent, smaller commits and better coordination between team members to minimize integration complexity.


