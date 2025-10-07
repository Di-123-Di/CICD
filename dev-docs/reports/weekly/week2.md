# Week 2

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [Implement DryrunCommand Base and Core Logic](https://github.com/CS7580-SEA-2025/tb-cicd/issues/14) | M | @Di-123-Di |
| [Complete Dryrun Integration and Testing](https://github.com/CS7580-SEA-2025/tb-cicd/issues/15) | S | @Di-123-Di |
| [Create High-Level System Design Diagram](https://github.com/CS7580-SEA-2025/tb-cicd/issues/16) | M | @linmengl28 |
| [Create Pipeline Execution Sequence Diagram](https://github.com/CS7580-SEA-2025/tb-cicd/issues/17) | S | @linmengl28, @Di-123-Di |
| [Create Report Request Sequence Diagram](https://github.com/CS7580-SEA-2025/tb-cicd/issues/18) | M | @linmengl28 |
| [Fix README Documentation](https://github.com/CS7580-SEA-2025/tb-cicd/issues/19) | M | @linmengl28 |
| [Update Tech-Stack Documentation](https://github.com/CS7580-SEA-2025/tb-cicd/issues/20) | S | @linmengl28 |
| [Create Week 2 Issues and Weekly Report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/21) | S | @Di-123-Di |

Notes:
- Code for Week 2 is in `main`; Week 1 implementation remains in `sprint1`.
- Dryrun validates input, then prints stage/job execution order in YAML-like format per spec.
- System design docs added under `dev-docs/design` (high-level, sequences, alternatives).

## Carry over tasks

*No carry over tasks for Week 2*

## New tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [Implement run: command parsing to execution dispatch](https://github.com/CS7580-SEA-2025/tb-cicd/issues/27) | M | @Di-123-Di |
| [Implement run: local executor and container command builder](https://github.com/CS7580-SEA-2025/tb-cicd/issues/28) | M | @Di-123-Di |
| [Extend YAML validation: needs non-empty and same-stage constraint](https://github.com/CS7580-SEA-2025/tb-cicd/issues/29) | M | @linmengl28 |
| [Improve error messages with precise types/locations for new rules](https://github.com/CS7580-SEA-2025/tb-cicd/issues/30) | M | @Di-123-Di |
| [Persist run records: schema and local storage wiring](https://github.com/CS7580-SEA-2025/tb-cicd/issues/31) | M | @linmengl28 |
| [Implement report: pipeline and run views](https://github.com/CS7580-SEA-2025/tb-cicd/issues/32) | M | @linmengl28 |
| [Implement report: stage and job views](https://github.com/CS7580-SEA-2025/tb-cicd/issues/33) | S | @Di-123-Di |
| [Add CI pipelines for PR, main, and release](https://github.com/CS7580-SEA-2025/tb-cicd/issues/34) | S | @linmengl28 |

## What worked this week?

1. **Parallel development: `dryrun` implementation (issues #14, #15) and system design work (issues #16, #17, #18)** – Enabled concurrent progress across CLI features and architectural planning, with active cross-review catching issues early.
2. **High flexibility and quick turnaround** – Both team members were flexible, identified issues promptly, and implemented fixes with short turnaround times.
3. **Improved developer experience** – CLI wrapper scripts eliminated the need to manually type `java -jar` commands, making local testing and development more convenient.
4. **Responsive to professor feedback** – Actively incorporated review feedback and made necessary code improvements to align with project requirements.

## What did not work this week?

1. **Process sequencing with PRs vs. pulling `main`** – At times code was pulled from `main` and updated before a teammate's PR was reviewed/merged, causing avoidable conflicts. We should first review/approve/merge the PR, then pull from `main` to update locally.
2. **Documentation lag** – Code implementation and design documentation updates were sometimes out of sync, requiring additional time to maintain consistency.
3. **Over-detailed sequence diagrams** – Initial sequence diagrams were too granular, making it easy to lose focus on key interactions and main flows.

