package com.company.cicd.database.entity;

/**
 * Enumeration representing the execution status of pipelines, stages, and jobs.
 */
public enum ExecutionStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    SKIPPED
}
