package com.company.cicd.common.validation;

/**
 * Enumeration of validation error types.
 * This helps categorize different types of validation errors for better error handling.
 */
public enum ErrorType {
    
    /**
     * Error when a required field is missing.
     */
    MISSING_FIELD("Missing required field"),
    
    /**
     * Error when a field has the wrong data type.
     */
    WRONG_TYPE("Wrong type of value given"),
    
    /**
     * Error when a value is invalid (e.g., empty string, null).
     */
    INVALID_VALUE("Invalid value"),
    
    /**
     * Error when there are duplicate values where uniqueness is required.
     */
    DUPLICATE_VALUE("Duplicate value"),
    
    /**
     * Error when a reference points to a non-existent item.
     */
    INVALID_REFERENCE("Invalid reference"),
    
    /**
     * Error when there's a circular dependency.
     */
    CIRCULAR_DEPENDENCY("Circular dependency detected"),
    
    /**
     * Error when a stage is empty (has no jobs).
     */
    EMPTY_STAGE("Empty stage"),
    
    /**
     * Error when parsing fails.
     */
    PARSE_ERROR("Parse error"),
    
    /**
     * Error when file operations fail.
     */
    FILE_ERROR("File error"),
    
    /**
     * General validation error.
     */
    VALIDATION_ERROR("Validation error");
    
    private final String description;
    
    /**
     * Constructor for error type.
     *
     * @param description the human-readable description of the error type
     */
    ErrorType(String description) {
        this.description = description;
    }
    
    /**
     * Gets the description of the error type.
     *
     * @return the description
     */
    public String getDescription() {
        return description;
    }
}
