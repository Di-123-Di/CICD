package com.company.cicd.common.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Container for validation results with detailed error information.
 * This class provides a structured way to collect and report validation errors.
 *
 * @param <T> the type of the validated object (optional)
 */
public class ValidationResult<T> {
    
    private final List<ValidationError> errors;
    private final boolean valid;
    private final T result;
    
    /**
     * Constructor for validation results.
     *
     * @param valid whether the validation passed
     * @param errors list of validation errors
     */
    public ValidationResult(boolean valid, List<ValidationError> errors) {
        this.valid = valid;
        if (errors != null) {
            this.errors = new ArrayList<>(errors);
        } else {
            this.errors = new ArrayList<>();
        }
        this.result = null;
    }
    
    /**
     * Constructor for validation results with result and errors.
     *
     * @param result the validated result
     * @param errors list of validation errors
     */
    public ValidationResult(T result, List<ValidationError> errors) {
        this.result = result;
        if (errors != null) {
            this.errors = new ArrayList<>(errors);
        } else {
            this.errors = new ArrayList<>();
        }
        this.valid = errors == null || errors.isEmpty();
    }
    
    /**
     * Constructor for successful validation with result.
     *
     * @param result the validated result
     */
    public ValidationResult(T result) {
        this.valid = true;
        this.errors = new ArrayList<>();
        this.result = result;
    }
    
    /**
     * Constructor for successful validation without result.
     */
    public ValidationResult() {
        this.valid = true;
        this.errors = new ArrayList<>();
        this.result = null;
    }
    
    /**
     * Constructor for failed validation with a single error.
     *
     * @param error the validation error
     */
    public ValidationResult(ValidationError error) {
        this.valid = false;
        this.errors = new ArrayList<>();
        this.errors.add(error);
        this.result = null;
    }
    
    /**
     * Gets the validated result.
     *
     * @return the result, or null if validation failed or no result
     */
    public T getResult() {
        return result;
    }
    
    /**
     * Checks if validation was successful.
     *
     * @return true if valid, false otherwise
     */
    public boolean isValid() {
        return valid;
    }
    
    /**
     * Checks if validation failed.
     *
     * @return true if invalid, false otherwise
     */
    public boolean isInvalid() {
        return !valid;
    }
    
    /**
     * Gets the list of validation errors.
     *
     * @return unmodifiable list of validation errors
     */
    public List<ValidationError> getErrors() {
        return Collections.unmodifiableList(errors);
    }
    
    /**
     * Gets the number of errors.
     *
     * @return the number of errors
     */
    public int getErrorCount() {
        return errors.size();
    }
    
    /**
     * Checks if there are any errors.
     *
     * @return true if there are errors, false otherwise
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }
    
    /**
     * Adds an error to the result.
     *
     * @param error the error to add
     */
    public void addError(ValidationError error) {
        if (error != null) {
            this.errors.add(error);
        }
    }
    
    /**
     * Adds multiple errors to the result.
     *
     * @param errorsToAdd the errors to add
     */
    public void addErrors(List<ValidationError> errorsToAdd) {
        if (errorsToAdd != null) {
            this.errors.addAll(errorsToAdd);
        }
    }
    
    /**
     * Creates a new validation result by combining this result with another.
     *
     * @param other the other validation result
     * @return a new combined validation result
     */
    public ValidationResult<T> combine(ValidationResult<?> other) {
        if (other == null) {
            return this;
        }
        
        List<ValidationError> combinedErrors = new ArrayList<>(this.errors);
        combinedErrors.addAll(other.getErrors());
        
        return new ValidationResult<>(this.valid && other.valid, combinedErrors);
    }
    
    /**
     * Formats all errors as a single string.
     *
     * @return formatted error messages, one per line
     */
    public String formatErrors() {
        if (errors.isEmpty()) {
            return "";
        }
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(errors.get(i).format());
        }
        return sb.toString();
    }
    
    @Override
    public String toString() {
        if (valid) {
            return "ValidationResult{valid=true}";
        } else {
            return "ValidationResult{valid=false, errors=" + errors.size() + "}";
        }
    }
}
