package com.company.cicd.common.validation;

/**
 * Represents a validation error with location information.
 * This class provides structured error information for IDE integration.
 */
public class ValidationError {
    
    private final String filename;
    private final int line;
    private final int column;
    private final String message;
    private final ErrorType type;
    
    /**
     * Types of validation errors.
     */
    public enum ErrorType {
        TYPE_MISMATCH,
        CYCLE_DETECTED,
        MISSING_REFERENCE,
        DUPLICATE_NAME,
        INVALID_VALUE,
        MISSING_REQUIRED_FIELD,
        YAML_PARSE_ERROR
    }
    
    /**
     * Constructor for validation errors.
     *
     * @param filename the file path where the error occurred
     * @param line the line number (1-based)
     * @param column the column number (1-based)
     * @param message the error message
     * @param type the type of error
     */
    public ValidationError(String filename, int line, int column, String message, ErrorType type) {
        this.filename = filename;
        this.line = line;
        this.column = column;
        this.message = message;
        this.type = type;
    }
    
    /**
     * Gets the filename.
     *
     * @return the filename
     */
    public String getFilename() {
        return filename;
    }
    
    /**
     * Gets the line number.
     *
     * @return the line number (1-based)
     */
    public int getLine() {
        return line;
    }
    
    /**
     * Gets the column number.
     *
     * @return the column number (1-based)
     */
    public int getColumn() {
        return column;
    }
    
    /**
     * Gets the error message.
     *
     * @return the error message
     */
    public String getMessage() {
        return message;
    }
    
    /**
     * Gets the error type.
     *
     * @return the error type
     */
    public ErrorType getType() {
        return type;
    }
    
    /**
     * Formats the error message in the required format:
     * filename:line:column:message
     *
     * @return the formatted error message
     */
    public String format() {
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
    
    @Override
    public String toString() {
        return format();
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        
        ValidationError that = (ValidationError) obj;
        return line == that.line &&
               column == that.column &&
               java.util.Objects.equals(filename, that.filename) &&
               java.util.Objects.equals(message, that.message) &&
               type == that.type;
    }
    
    @Override
    public int hashCode() {
        return java.util.Objects.hash(filename, line, column, message, type);
    }
}
