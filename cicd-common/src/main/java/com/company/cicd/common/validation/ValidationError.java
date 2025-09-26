package com.company.cicd.common.validation;

import java.util.Objects;

/**
 * Represents a validation error with location information.
 * This class provides structured error reporting with file, line, and column information.
 */
public class ValidationError {
    
    private final String filePath;
    private final int lineNumber;
    private final int columnNumber;
    private final String message;
    private final ErrorType errorType;
    
    /**
     * Constructor for creating a validation error.
     *
     * @param filePath the path to the file where the error occurred
     * @param lineNumber the line number where the error occurred
     * @param columnNumber the column number where the error occurred
     * @param message the error message
     * @param errorType the type of error
     */
    public ValidationError(String filePath, int lineNumber, int columnNumber, 
                          String message, ErrorType errorType) {
        this.filePath = filePath;
        this.lineNumber = lineNumber;
        this.columnNumber = columnNumber;
        this.message = message;
        this.errorType = errorType;
    }
    
    /**
     * Gets the file path where the error occurred.
     *
     * @return the file path
     */
    public String getFilePath() {
        return filePath;
    }
    
    /**
     * Gets the line number where the error occurred.
     *
     * @return the line number
     */
    public int getLineNumber() {
        return lineNumber;
    }
    
    /**
     * Gets the column number where the error occurred.
     *
     * @return the column number
     */
    public int getColumnNumber() {
        return columnNumber;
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
     * Gets the type of error.
     *
     * @return the error type
     */
    public ErrorType getErrorType() {
        return errorType;
    }
    
    /**
     * Formats the error message in the required format:
     * &lt;filename-path&gt;:&lt;line-number&gt;:&lt;column-number&gt;:&lt;error-message&gt;
     *
     * @return the formatted error message
     */
    public String getFormattedMessage() {
        return String.format("%s:%d:%d: %s", filePath, lineNumber, columnNumber, message);
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ValidationError that = (ValidationError) o;
        return lineNumber == that.lineNumber &&
               columnNumber == that.columnNumber &&
               Objects.equals(filePath, that.filePath) &&
               Objects.equals(message, that.message) &&
               errorType == that.errorType;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(filePath, lineNumber, columnNumber, message, errorType);
    }
    
    @Override
    public String toString() {
        return "ValidationError{" +
               "filePath='" + filePath + '\'' +
               ", lineNumber=" + lineNumber +
               ", columnNumber=" + columnNumber +
               ", message='" + message + '\'' +
               ", errorType=" + errorType +
               '}';
    }
}
