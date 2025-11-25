package com.company.cicd.common.validation;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for ArtifactPatternValidator.
 */
class ArtifactPatternValidatorTest {

    private final ArtifactPatternValidator validator = new ArtifactPatternValidator();

    @Test
    void validatePattern_singleFile_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("README.md");
        assertThat(result.isValid()).isTrue();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void validatePattern_directory_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_singleStarPattern_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("READ*");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_extensionPattern_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("*.java");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_singleStarDirectory_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/*/doc/");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_doubleStarPattern_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/**/doc/");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_doubleStarAtStart_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("**/doc/");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_doubleStarAtEnd_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/**");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_null_returnsInvalid() {
        ValidationResult<Void> result = validator.validatePattern(null);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
        assertThat(result.getErrors().get(0).getMessage()).contains("cannot be null or empty");
    }

    @Test
    void validatePattern_empty_returnsInvalid() {
        ValidationResult<Void> result = validator.validatePattern("");
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
    }

    @Test
    void validatePattern_whitespaceOnly_returnsInvalid() {
        ValidationResult<Void> result = validator.validatePattern("   ");
        assertThat(result.isValid()).isFalse();
    }

    @Test
    void validatePattern_absolutePath_returnsInvalid() {
        ValidationResult<Void> result = validator.validatePattern("/build/app.jar");
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors().get(0).getMessage()).contains("relative path");
    }

    @Test
    void validatePattern_tripleStar_returnsInvalid() {
        ValidationResult<Void> result = validator.validatePattern("build/***/doc/");
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors().get(0).getMessage()).contains("Invalid use of **");
    }

    @Test
    void validatePattern_invalidCharacters_returnsInvalid() {
        ValidationResult<Void> result = validator.validatePattern("build/app@jar");
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors().get(0).getMessage()).contains("invalid characters");
    }

    @Test
    void validatePatterns_listOfValidPatterns_returnsValid() {
        List<String> patterns = Arrays.asList("README.md", "build/", "*.java", "build/**/doc/");
        ValidationResult<Void> result = validator.validatePatterns(patterns);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePatterns_listWithInvalidPattern_returnsInvalid() {
        List<String> patterns = Arrays.asList("README.md", "/invalid", "*.java");
        ValidationResult<Void> result = validator.validatePatterns(patterns);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
    }

    @Test
    void validatePatterns_null_returnsValid() {
        ValidationResult<Void> result = validator.validatePatterns(null);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_complexPattern_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/distribution/app.jar");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_patternWithHyphen_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/my-app.jar");
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validatePattern_patternWithUnderscore_returnsValid() {
        ValidationResult<Void> result = validator.validatePattern("build/my_app.jar");
        assertThat(result.isValid()).isTrue();
    }
}

