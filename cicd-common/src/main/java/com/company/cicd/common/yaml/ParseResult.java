package com.company.cicd.common.yaml;

import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.validation.ValidationError;

import java.util.Objects;

/**
 * Represents the result of a YAML parsing operation.
 * Contains either a successfully parsed configuration or validation errors.
 *
 * @param <T> the type of the parsed object
 */
public class ParseResult<T> {
    
    private final T result;
    private final ValidationResult validationResult;
    
    /**
     * Constructor for creating a parse result.
     *
     * @param result the parsed result (can be null if parsing failed)
     * @param validationResult the validation result containing any errors
     */
    public ParseResult(T result, ValidationResult validationResult) {
        this.result = result;
        if (validationResult != null) {
            this.validationResult = createDefensiveCopy(validationResult);
        } else {
            this.validationResult = null;
        }
    }
    
    /**
     * Gets the parsed result.
     *
     * @return the parsed result, or null if parsing failed
     */
    public T getResult() {
        return result;
    }
    
    /**
     * Gets the validation result.
     *
     * @return the validation result
     */
    public ValidationResult getValidationResult() {
        if (validationResult != null) {
            return createDefensiveCopy(validationResult);
        } else {
            return null;
        }
    }
    
    /**
     * Checks if the parsing was successful.
     *
     * @return true if parsing was successful and there are no validation errors
     */
    public boolean isSuccess() {
        return result != null && validationResult.isValid();
    }
    
    /**
     * Checks if the parsing failed.
     *
     * @return true if parsing failed or there are validation errors
     */
    public boolean isFailure() {
        return !isSuccess();
    }
    
    /**
     * Gets the parsed result if successful, otherwise throws an exception.
     *
     * @return the parsed result
     * @throws IllegalStateException if parsing failed
     */
    public T getResultOrThrow() {
        if (isSuccess()) {
            return result;
        } else {
            throw new IllegalStateException("Parsing failed: " + validationResult.getSummary());
        }
    }
    
    /**
     * Creates a defensive copy of a ValidationResult.
     *
     * @param original the original ValidationResult
     * @return a defensive copy
     */
    private ValidationResult createDefensiveCopy(ValidationResult original) {
        ValidationResult copy = new ValidationResult(original.getFilePath());
        for (ValidationError error : original.getErrors()) {
            copy.addError(error);
        }
        return copy;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ParseResult<?> that = (ParseResult<?>) o;
        return Objects.equals(result, that.result) &&
               Objects.equals(validationResult, that.validationResult);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(result, validationResult);
    }
    
    @Override
    public String toString() {
        return "ParseResult{" +
               "result=" + result +
               ", validationResult=" + validationResult +
               '}';
    }
}
