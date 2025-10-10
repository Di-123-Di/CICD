package com.company.cicd.common.dto.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Enumeration representing the status of a pipeline execution.
 */
public enum ExecutionStatus {

    /**
     * Pipeline execution is pending.
     */
    PENDING("pending"),

    /**
     * Pipeline execution is currently running.
     */
    RUNNING("running"),

    /**
     * Pipeline execution completed successfully.
     */
    SUCCESS("success"),

    /**
     * Pipeline execution failed.
     */
    FAILED("failed");

    private final String value;

    /**
     * Constructor for ExecutionStatus enum.
     *
     * @param value the string value
     */
    ExecutionStatus(String value) {
        this.value = value;
    }

    /**
     * Gets the string value of the status.
     *
     * @return the string value
     */
    @JsonValue
    public String getValue() {
        return value;
    }

    /**
     * Creates an ExecutionStatus from a string value.
     *
     * @param value the string value
     * @return the corresponding ExecutionStatus
     * @throws IllegalArgumentException if the value is not recognized
     */
    @JsonCreator
    public static ExecutionStatus fromValue(String value) {
        if (value == null) {
            return null;
        }

        for (ExecutionStatus status : ExecutionStatus.values()) {
            if (status.value.equalsIgnoreCase(value)) {
                return status;
            }
        }

        throw new IllegalArgumentException("Unknown ExecutionStatus value: " + value);
    }

    /**
     * Checks if the status represents a completed state.
     *
     * @return true if completed (SUCCESS or FAILED), false otherwise
     */
    public boolean isCompleted() {
        return this == SUCCESS || this == FAILED;
    }

    /**
     * Checks if the status represents a successful completion.
     *
     * @return true if successful, false otherwise
     */
    public boolean isSuccess() {
        return this == SUCCESS;
    }

    /**
     * Checks if the status represents a failure.
     *
     * @return true if failed, false otherwise
     */
    public boolean isFailed() {
        return this == FAILED;
    }

    /**
     * Checks if the status represents an active state.
     *
     * @return true if active (PENDING or RUNNING), false otherwise
     */
    public boolean isActive() {
        return this == PENDING || this == RUNNING;
    }

    @Override
    public String toString() {
        return value;
    }
}
