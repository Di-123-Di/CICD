package com.company.cicd.common.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Validates artifact pattern specifications.
 * Supports single files, directories, and pattern matching with * and **.
 */
public class ArtifactPatternValidator {

    /**
     * Validates an artifact specification pattern.
     * 
     * @param pattern the artifact pattern to validate
     * @return ValidationResult with errors if any
     */
    public ValidationResult<Void> validatePattern(String pattern) {
        if (pattern == null || pattern.trim().isEmpty()) {
            ValidationError error = new ValidationError(
                "", 1, 1,
                "Artifact pattern cannot be null or empty",
                ValidationError.ErrorType.INVALID_VALUE
            );
            return new ValidationResult<>(error);
        }

        String trimmed = pattern.trim();
        List<ValidationError> errors = new ArrayList<>();

        // Check for invalid characters or patterns
        if (containsInvalidCharacters(trimmed)) {
            ValidationError error = new ValidationError(
                "", 1, 1,
                "Artifact pattern contains invalid characters: " + pattern,
                ValidationError.ErrorType.INVALID_VALUE
            );
            errors.add(error);
        }

        // Check for invalid use of ** (must be used for directory matching)
        if (hasInvalidDoubleStar(trimmed)) {
            ValidationError error = new ValidationError(
                "", 1, 1,
                "Invalid use of ** in pattern: " + pattern + ". ** can only be used for directory matching",
                ValidationError.ErrorType.INVALID_VALUE
            );
            errors.add(error);
        }

        // Check for relative path (should not start with /)
        if (trimmed.startsWith("/")) {
            ValidationError error = new ValidationError(
                "", 1, 1,
                "Artifact pattern must be a relative path (cannot start with /): " + pattern,
                ValidationError.ErrorType.INVALID_VALUE
            );
            errors.add(error);
        }

        if (errors.isEmpty()) {
            return new ValidationResult<>(true, new ArrayList<>());
        } else {
            return new ValidationResult<>(false, errors);
        }
    }

    /**
     * Checks if the pattern contains invalid characters.
     * Valid characters: alphanumeric, forward slash, asterisk, dot, hyphen, underscore
     */
    private boolean containsInvalidCharacters(String pattern) {
        // Allow alphanumeric, forward slash, asterisk, dot, hyphen, underscore
        Pattern validPattern = Pattern.compile("^[a-zA-Z0-9/.*_\\-]+$");
        return !validPattern.matcher(pattern).matches();
    }

    /**
     * Checks for invalid use of double star (**).
     * Double star can only appear in directory context, such as at the start (followed by /),
     * between slashes, or at the end (preceded by /).
     */
    private boolean hasInvalidDoubleStar(String pattern) {
        // Check if ** appears but not in valid directory context
        if (pattern.contains("**")) {
            // Valid: **/, /**/, /** at end, or between slashes
            // Invalid: ** in middle of filename, ***, etc.
            
            // Check for *** (triple star)
            if (pattern.contains("***")) {
                return true;
            }
            
            // Check if ** is used in filename context (not directory)
            // Pattern: ** should be followed by / or at end, or preceded by /
            String doubleStarPattern = "\\*\\*";
            if (!pattern.matches(".*" + doubleStarPattern + "/.*") 
                && !pattern.matches(".*/" + doubleStarPattern + "/.*")
                && !pattern.matches(".*/" + doubleStarPattern + "$")
                && !pattern.matches("^" + doubleStarPattern + "/.*")) {
                // Check if ** appears in a filename (has characters after ** that are not /)
                int doubleStarIndex = pattern.indexOf("**");
                if (doubleStarIndex >= 0 && doubleStarIndex + 2 < pattern.length()) {
                    char afterDoubleStar = pattern.charAt(doubleStarIndex + 2);
                    if (afterDoubleStar != '/') {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Validates a list of artifact patterns.
     * 
     * @param patterns the list of artifact patterns to validate
     * @return ValidationResult with errors if any
     */
    public ValidationResult<Void> validatePatterns(List<String> patterns) {
        if (patterns == null) {
            return new ValidationResult<>(true, new ArrayList<>());
        }

        List<ValidationError> errors = new ArrayList<>();
        for (int i = 0; i < patterns.size(); i++) {
            String pattern = patterns.get(i);
            ValidationResult<Void> result = validatePattern(pattern);
            if (!result.isValid()) {
                errors.addAll(result.getErrors());
            }
        }

        if (errors.isEmpty()) {
            return new ValidationResult<>(true, new ArrayList<>());
        } else {
            return new ValidationResult<>(false, errors);
        }
    }
}

