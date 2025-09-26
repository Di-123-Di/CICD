package com.company.cicd.common.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Represents the result of a validation operation.
 * Contains a list of validation errors and provides utility methods for checking validity.
 */
public class ValidationResult {
    
    private final List<ValidationError> errors;
    private final String filePath;
    
    /**
     * Constructor for creating a validation result.
     *
     * @param filePath the path to the file that was validated
     */
    public ValidationResult(String filePath) {
        this.filePath = filePath;
        this.errors = new ArrayList<>();
    }
    
    /**
     * Adds a validation error to the result.
     *
     * @param error the validation error to add
     */
    public void addError(ValidationError error) {
        if (error != null) {
            errors.add(error);
        }
    }
    
    /**
     * Adds a validation error with the specified parameters.
     *
     * @param lineNumber the line number where the error occurred
     * @param columnNumber the column number where the error occurred
     * @param message the error message
     * @param errorType the type of error
     */
    public void addError(int lineNumber, int columnNumber, String message, ErrorType errorType) {
        addError(new ValidationError(filePath, lineNumber, columnNumber, message, errorType));
    }
    
    /**
     * Adds a validation error with line number only (column number defaults to 0).
     *
     * @param lineNumber the line number where the error occurred
     * @param message the error message
     * @param errorType the type of error
     */
    public void addError(int lineNumber, String message, ErrorType errorType) {
        addError(lineNumber, 0, message, errorType);
    }
    
    /**
     * Checks if the validation was successful (no errors).
     *
     * @return true if there are no errors, false otherwise
     */
    public boolean isValid() {
        return errors.isEmpty();
    }
    
    /**
     * Checks if the validation failed (has errors).
     *
     * @return true if there are errors, false otherwise
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }
    
    /**
     * Gets the number of validation errors.
     *
     * @return the number of errors
     */
    public int getErrorCount() {
        return errors.size();
    }
    
    /**
     * Gets an unmodifiable list of all validation errors.
     *
     * @return the list of validation errors
     */
    public List<ValidationError> getErrors() {
        return Collections.unmodifiableList(errors);
    }
    
    /**
     * Gets the file path that was validated.
     *
     * @return the file path
     */
    public String getFilePath() {
        return filePath;
    }
    
    /**
     * Gets all error messages formatted as strings.
     *
     * @return the list of formatted error messages
     */
    public List<String> getFormattedErrors() {
        return errors.stream()
                .map(ValidationError::getFormattedMessage)
                .toList();
    }
    
    /**
     * Gets a summary of the validation result.
     *
     * @return a string summary of the validation result
     */
    public String getSummary() {
        if (isValid()) {
            return String.format("Validation successful for file: %s", filePath);
        } else {
            return String.format("Validation failed for file: %s with %d error(s)", 
                               filePath, getErrorCount());
        }
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ValidationResult that = (ValidationResult) o;
        return Objects.equals(errors, that.errors) &&
               Objects.equals(filePath, that.filePath);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(errors, filePath);
    }
    
    @Override
    public String toString() {
        return "ValidationResult{" +
               "errors=" + errors +
               ", filePath='" + filePath + '\'' +
               '}';
    }
}
