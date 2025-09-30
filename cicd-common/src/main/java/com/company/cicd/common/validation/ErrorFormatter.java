package com.company.cicd.common.validation;

import java.util.List;

/**
 * Utility class for formatting validation errors in the required format.
 * This class provides methods to format errors for IDE integration.
 */
public class ErrorFormatter {
    
    /**
     * Formats a single validation error in the required format:
     * filename:line:column:message
     *
     * @param error the validation error
     * @return the formatted error message
     */
    public static String format(ValidationError error) {
        if (error == null) {
            return "";
        }
        return error.format();
    }
    
    /**
     * Formats multiple validation errors, one per line.
     *
     * @param errors the list of validation errors
     * @return formatted error messages, one per line
     */
    public static String format(List<ValidationError> errors) {
        if (errors == null || errors.isEmpty()) {
            return "";
        }
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(format(errors.get(i)));
        }
        return sb.toString();
    }
    
    /**
     * Formats a type mismatch error.
     *
     * @param filename the file path
     * @param line the line number
     * @param column the column number
     * @param key the YAML key that has the wrong type
     * @param expectedType the expected type
     * @param actualValue the actual value that was provided
     * @return formatted error message
     */
    public static String formatTypeMismatch(String filename, int line, int column, 
                                          String key, String expectedType, Object actualValue) {
        String message = String.format("wrong type of value given for `%s` key. Expected value of type %s, given %s",
                key, expectedType, actualValue);
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
    
    /**
     * Formats a cycle detection error.
     *
     * @param filename the file path
     * @param line the line number
     * @param column the column number
     * @param cycleJobs the list of job names that form the cycle
     * @return formatted error message
     */
    public static String formatCycleDetected(String filename, int line, int column, List<String> cycleJobs) {
        if (cycleJobs == null || cycleJobs.isEmpty()) {
            return String.format("%s:%d:%d: cycle detected in `needs` requirements", filename, line, column);
        }
        
        String cyclePath = String.join(" -> ", cycleJobs);
        String message = String.format("cycle detected in `needs` requirements. %s", cyclePath);
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
    
    /**
     * Formats a missing reference error.
     *
     * @param filename the file path
     * @param line the line number
     * @param column the column number
     * @param jobName the job that references the missing job
     * @param missingJob the missing job name
     * @return formatted error message
     */
    public static String formatMissingReference(String filename, int line, int column, 
                                              String jobName, String missingJob) {
        String message = String.format("job `%s` references non-existent job `%s`", jobName, missingJob);
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
    
    /**
     * Formats a duplicate name error.
     *
     * @param filename the file path
     * @param line the line number
     * @param column the column number
     * @param nameType the type of name (job, stage, etc.)
     * @param name the duplicate name
     * @return formatted error message
     */
    public static String formatDuplicateName(String filename, int line, int column, 
                                           String nameType, String name) {
        String message = String.format("duplicate %s name `%s`", nameType, name);
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
    
    /**
     * Formats a missing required field error.
     *
     * @param filename the file path
     * @param line the line number
     * @param column the column number
     * @param fieldName the missing field name
     * @param context the context where the field is missing
     * @return formatted error message
     */
    public static String formatMissingField(String filename, int line, int column, 
                                          String fieldName, String context) {
        String message = String.format("missing required field `%s` in %s", fieldName, context);
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
    
    /**
     * Formats a YAML parse error.
     *
     * @param filename the file path
     * @param line the line number
     * @param column the column number
     * @param parseError the original parse error message
     * @return formatted error message
     */
    public static String formatYamlParseError(String filename, int line, int column, String parseError) {
        String message = String.format("YAML parse error: %s", parseError);
        return String.format("%s:%d:%d: %s", filename, line, column, message);
    }
}
