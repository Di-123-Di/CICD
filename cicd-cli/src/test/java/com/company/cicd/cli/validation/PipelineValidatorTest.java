package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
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
    void validate_WithNullConfig_ShouldReturnFalse() {
        // Given
        PipelineConfiguration config = null;
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithNoStages_ShouldReturnFalse() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithEmptyStagesList_ShouldReturnFalse() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(Arrays.asList());
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithDuplicateStageNames_ShouldReturnFalse() {
        // Given
        Stage stage1 = new Stage("build", Arrays.asList());
        Stage stage2 = new Stage("build", Arrays.asList());
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage1, stage2));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithEmptyStage_ShouldReturnFalse() {
        // Given
        Stage emptyStage = new Stage("build", Arrays.asList());
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(emptyStage));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithDuplicateJobNames_ShouldReturnFalse() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("echo 'test1'"));
        Job job2 = new Job("test", "deploy", Arrays.asList("echo 'test2'"));
        Stage stage1 = new Stage("build", Arrays.asList(job1));
        Stage stage2 = new Stage("deploy", Arrays.asList(job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage1, stage2));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithInvalidJobReference_ShouldReturnFalse() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("echo 'test'"));
        job1.setNeeds(Arrays.asList("nonexistent-job"));
        Stage stage = new Stage("build", Arrays.asList(job1));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithCircularDependency_ShouldReturnFalse() {
        // Given
        Job job1 = new Job("job1", "build", Arrays.asList("echo 'job1'"));
        job1.setNeeds(Arrays.asList("job2"));
        
        Job job2 = new Job("job2", "build", Arrays.asList("echo 'job2'"));
        job2.setNeeds(Arrays.asList("job1"));
        
        Stage stage = new Stage("build", Arrays.asList(job1, job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithValidConfiguration_ShouldReturnTrue() {
        // Given
        Job job1 = new Job("build", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "test", Arrays.asList("mvn test"));
        job2.setNeeds(Arrays.asList("build"));
        
        Stage buildStage = new Stage("build", Arrays.asList(job1));
        Stage testStage = new Stage("test", Arrays.asList(job2));
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(buildStage, testStage));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isTrue();
    }
    
    @Test
    void validate_WithComplexValidConfiguration_ShouldReturnTrue() {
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
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isTrue();
    }
    
    @Test
    void validate_WithNullStage_ShouldReturnFalse() {
        // Given
        List<Stage> stages = Arrays.asList(null, new Stage("valid", Arrays.asList(new Job("job", "valid", Arrays.asList("script")))));
        PipelineConfiguration config = new PipelineConfiguration(stages);
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
    
    @Test
    void validate_WithNullJob_ShouldReturnFalse() {
        // Given
        List<Job> jobs = Arrays.asList(null, new Job("valid", "build", Arrays.asList("echo 'test'")));
        Stage stage = new Stage("build", jobs);
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(stage));
        
        // When
        boolean result = validator.validate(config);
        
        // Then
        assertThat(result).isFalse();
    }
}