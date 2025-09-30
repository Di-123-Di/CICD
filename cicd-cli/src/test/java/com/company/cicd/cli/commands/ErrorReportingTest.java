package com.company.cicd.cli.commands;

import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.YamlParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for error reporting functionality.
 * This class verifies that error messages are formatted correctly for IDE integration.
 */
public class ErrorReportingTest {
    
    private YamlParser yamlParser;
    private String testDir;
    
    @BeforeEach
    void setUp() {
        yamlParser = new YamlParser();
        testDir = "../.pipelines";
    }
    
    @Test
    void testTypeMismatchError() {
        String filename = testDir + "/type-mismatch.yaml";
        ValidationResult<PipelineConfiguration> result = yamlParser.parseFileWithLocation(filename);
        
        // YAML parsing should succeed (Jackson converts 123 to "123")
        assertTrue(result.isValid());
        assertNotNull(result.getResult());
        
        // But validation should catch the type mismatch
        PipelineValidator validator = new PipelineValidator(filename);
        ValidationResult<?> validationResult = validator.validate(result.getResult());
        
        assertTrue(validationResult.isInvalid());
        assertFalse(validationResult.getErrors().isEmpty());
        
        ValidationError error = validationResult.getErrors().get(0);
        assertTrue(error.format().contains("type-mismatch.yaml"));
        assertTrue(error.format().contains("wrong type"));
        assertTrue(error.format().contains("Expected"));
        assertTrue(error.format().contains("given"));
    }
    
    @Test
    void testCycleDetectionError() {
        String filename = testDir + "/cycle-dependency.yaml";
        ValidationResult<PipelineConfiguration> result = yamlParser.parseFileWithLocation(filename);
        
        if (result.isValid()) {
            // If YAML parsing succeeded, test the validator
            PipelineValidator validator = new PipelineValidator(filename);
            ValidationResult<?> validationResult = validator.validate(result.getResult());
            
            assertTrue(validationResult.isInvalid());
            assertFalse(validationResult.getErrors().isEmpty());
            
            ValidationError error = validationResult.getErrors().get(0);
            assertTrue(error.format().contains("cycle-dependency.yaml"));
            assertTrue(error.format().contains("cycle detected"));
            assertTrue(error.format().contains("needs"));
        }
    }
    
    @Test
    void testMissingReferenceError() {
        String filename = testDir + "/missing-reference.yaml";
        ValidationResult<PipelineConfiguration> result = yamlParser.parseFileWithLocation(filename);
        
        if (result.isValid()) {
            // If YAML parsing succeeded, test the validator
            PipelineValidator validator = new PipelineValidator(filename);
            ValidationResult<?> validationResult = validator.validate(result.getResult());
            
            assertTrue(validationResult.isInvalid());
            assertFalse(validationResult.getErrors().isEmpty());
            
            ValidationError error = validationResult.getErrors().get(0);
            assertTrue(error.format().contains("missing-reference.yaml"));
            assertTrue(error.format().contains("references non-existent job"));
        }
    }
    
    @Test
    void testDuplicateNameError() {
        String filename = testDir + "/duplicate-names.yaml";
        ValidationResult<PipelineConfiguration> result = yamlParser.parseFileWithLocation(filename);
        
        if (result.isValid()) {
            // If YAML parsing succeeded, test the validator
            PipelineValidator validator = new PipelineValidator(filename);
            ValidationResult<?> validationResult = validator.validate(result.getResult());
            
            assertTrue(validationResult.isInvalid());
            assertFalse(validationResult.getErrors().isEmpty());
            
            ValidationError error = validationResult.getErrors().get(0);
            assertTrue(error.format().contains("duplicate-names.yaml"));
            assertTrue(error.format().contains("duplicate job name"));
        }
    }
    
    @Test
    void testErrorFormat() {
        ValidationError error = new ValidationError(
            "test.yaml", 4, 13,
            "wrong type of value given for `name` key. Expected value of type String, given 3",
            ValidationError.ErrorType.TYPE_MISMATCH
        );
        
        String formatted = error.format();
        assertEquals("test.yaml:4:13: wrong type of value given for `name` key. Expected value of type String, given 3", formatted);
    }
    
    @Test
    void testCycleErrorFormat() {
        ValidationError error = new ValidationError(
            "test.yaml", 24, 8,
            "cycle detected in `needs` requirements. J1 -> J2 -> J4 -> J1",
            ValidationError.ErrorType.CYCLE_DETECTED
        );
        
        String formatted = error.format();
        assertEquals("test.yaml:24:8: cycle detected in `needs` requirements. J1 -> J2 -> J4 -> J1", formatted);
    }
}
