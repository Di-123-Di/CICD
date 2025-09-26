package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ErrorType;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for PipelineValidator.
 * Tests all validation rules as specified in the requirements.
 */
class PipelineValidatorTest {
    
    private PipelineValidator validator;
    
    @BeforeEach
    void setUp() {
        validator = new PipelineValidator();
    }
    
    @Test
    void validate_WithNullConfig_ShouldReturnError() {
        // Given
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(null, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("Pipeline configuration is null");
        assertThat(result.getErrors().get(0).getErrorType()).isEqualTo(ErrorType.VALIDATION_ERROR);
    }
    
    @Test
    void validate_WithNoStages_ShouldReturnError() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("At least 1 stage must be defined");
        assertThat(result.getErrors().get(0).getErrorType()).isEqualTo(ErrorType.MISSING_FIELD);
    }
    
    @Test
    void validate_WithEmptyStagesList_ShouldReturnError() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(Arrays.asList());
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("At least 1 stage must be defined");
    }
    
    @Test
    void validate_WithDuplicateStageNames_ShouldReturnError() {
        // Given
        Stage stage1 = new Stage("build", Arrays.asList());
        Stage stage2 = new Stage("build", Arrays.asList());
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage1, stage2));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(3); // Duplicate name + empty stage + duplicate name again
        assertThat(result.getErrors().stream()
                .anyMatch(error -> error.getMessage().contains("Duplicate stage name: build")))
                .isTrue();
    }
    
    @Test
    void validate_WithEmptyStage_ShouldReturnError() {
        // Given
        Stage emptyStage = new Stage("build", Arrays.asList());
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(emptyStage));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("Stage 'build' is empty");
        assertThat(result.getErrors().get(0).getErrorType()).isEqualTo(ErrorType.EMPTY_STAGE);
    }
    
    @Test
    void validate_WithDuplicateJobNames_ShouldReturnError() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("echo 'test1'"));
        Job job2 = new Job("test", "deploy", Arrays.asList("echo 'test2'"));
        Stage stage1 = new Stage("build", Arrays.asList(job1));
        Stage stage2 = new Stage("deploy", Arrays.asList(job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage1, stage2));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("Duplicate job name: test");
        assertThat(result.getErrors().get(0).getErrorType()).isEqualTo(ErrorType.DUPLICATE_VALUE);
    }
    
    @Test
    void validate_WithInvalidJobReference_ShouldReturnError() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("echo 'test'"));
        job1.setNeeds(Arrays.asList("nonexistent-job"));
        Stage stage = new Stage("build", Arrays.asList(job1));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("references non-existent job: nonexistent-job");
        assertThat(result.getErrors().get(0).getErrorType()).isEqualTo(ErrorType.INVALID_REFERENCE);
    }
    
    @Test
    void validate_WithCircularDependency_ShouldReturnError() {
        // Given
        Job job1 = new Job("job1", "build", Arrays.asList("echo 'job1'"));
        job1.setNeeds(Arrays.asList("job2"));
        
        Job job2 = new Job("job2", "build", Arrays.asList("echo 'job2'"));
        job2.setNeeds(Arrays.asList("job1"));
        
        Stage stage = new Stage("build", Arrays.asList(job1, job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("Cycle detected in 'needs' requirements");
        assertThat(result.getErrors().get(0).getErrorType()).isEqualTo(ErrorType.CIRCULAR_DEPENDENCY);
    }
    
    @Test
    void validate_WithValidConfiguration_ShouldPass() {
        // Given
        Job job1 = new Job("build", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "test", Arrays.asList("mvn test"));
        job2.setNeeds(Arrays.asList("build"));
        
        Stage buildStage = new Stage("build", Arrays.asList(job1));
        Stage testStage = new Stage("test", Arrays.asList(job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(buildStage, testStage));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrorCount()).isEqualTo(0);
    }
    
    @Test
    void validate_WithComplexValidConfiguration_ShouldPass() {
        // Given
        Job job1 = new Job("compile", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("package", "build", Arrays.asList("mvn package"));
        job2.setNeeds(Arrays.asList("compile"));
        
        Job job3 = new Job("unit-test", "test", Arrays.asList("mvn test"));
        job3.setNeeds(Arrays.asList("package"));
        
        Job job4 = new Job("integration-test", "test", Arrays.asList("mvn verify"));
        job4.setNeeds(Arrays.asList("package"));
        
        Job job5 = new Job("deploy", "deploy", Arrays.asList("mvn deploy"));
        job5.setNeeds(Arrays.asList("unit-test", "integration-test"));
        
        Stage buildStage = new Stage("build", Arrays.asList(job1, job2));
        Stage testStage = new Stage("test", Arrays.asList(job3, job4));
        Stage deployStage = new Stage("deploy", Arrays.asList(job5));
        
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(buildStage, testStage, deployStage));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrorCount()).isEqualTo(0);
    }
    
    @Test
    void getAllJobNames_WithValidConfig_ShouldReturnAllJobNames() {
        // Given
        Job job1 = new Job("build", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "test", Arrays.asList("mvn test"));
        Stage buildStage = new Stage("build", Arrays.asList(job1));
        Stage testStage = new Stage("test", Arrays.asList(job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(buildStage, testStage));
        
        // When
        Set<String> jobNames = validator.getAllJobNames(config);
        
        // Then
        assertThat(jobNames).containsExactlyInAnyOrder("build", "test");
    }
    
    @Test
    void getAllStageNames_WithValidConfig_ShouldReturnAllStageNames() {
        // Given
        Job job1 = new Job("build", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "test", Arrays.asList("mvn test"));
        Stage buildStage = new Stage("build", Arrays.asList(job1));
        Stage testStage = new Stage("test", Arrays.asList(job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(buildStage, testStage));
        
        // When
        Set<String> stageNames = validator.getAllStageNames(config);
        
        // Then
        assertThat(stageNames).containsExactlyInAnyOrder("build", "test");
    }
    
    @Test
    void validate_WithNullStage_ShouldHandleGracefully() {
        // Given
        List<Stage> stages = Arrays.asList(null, new Stage("valid", Arrays.asList()));
        PipelineConfiguration config = new PipelineConfiguration(stages);
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(2); // Null stage + empty stage
        assertThat(result.getErrors().stream()
                .anyMatch(error -> error.getMessage().contains("Stage at index 0 is null")))
                .isTrue();
    }
    
    @Test
    void validate_WithNullJob_ShouldHandleGracefully() {
        // Given
        List<Job> jobs = Arrays.asList(null, new Job("valid", "build", Arrays.asList("echo 'test'")));
        Stage stage = new Stage("build", jobs);
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage));
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = validator.validate(config, filePath);
        
        // Then
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("Job at index 0 is null");
    }
}
