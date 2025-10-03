package com.company.cicd.common.execution;

import com.company.cicd.common.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for ExecutionPlanGenerator.
 */
public class ExecutionPlanGeneratorTest {
    
    private ExecutionPlanGenerator generator;
    
    @BeforeEach
    void setUp() {
        generator = new ExecutionPlanGenerator();
    }
    
    @Test
    void generateExecutionPlan_simplePipeline_returnsCorrectPlan() {
        // Given
        PipelineConfiguration config = createSimplePipeline();
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).hasSize(2);
        
        ExecutionStage buildStage = plan.getStages().get(0);
        assertThat(buildStage.getName()).isEqualTo("build");
        assertThat(buildStage.getJobs()).hasSize(1);
        assertThat(buildStage.getJobs().get(0).getName()).isEqualTo("compile");
        
        ExecutionStage testStage = plan.getStages().get(1);
        assertThat(testStage.getName()).isEqualTo("test");
        assertThat(testStage.getJobs()).hasSize(1);
        assertThat(testStage.getJobs().get(0).getName()).isEqualTo("test");
    }
    
    @Test
    void generateExecutionPlan_pipelineWithDependencies_returnsCorrectOrder() {
        // Given
        PipelineConfiguration config = createPipelineWithDependencies();
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).hasSize(2);
        
        ExecutionStage testStage = plan.getStages().get(1);
        assertThat(testStage.getJobs()).hasSize(2);
        
        // Check that jobs are ordered by dependencies
        List<ExecutionJob> jobs = testStage.getJobs();
        assertThat(jobs.get(0).getName()).isEqualTo("unit-test");
        assertThat(jobs.get(1).getName()).isEqualTo("integration-test");
    }
    
    @Test
    void generateExecutionPlan_nullConfiguration_throwsException() {
        // When & Then
        assertThatThrownBy(() -> generator.generateExecutionPlan(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Pipeline configuration cannot be null");
    }
    
    @Test
    void generateExecutionPlan_emptyStages_throwsException() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        
        // When & Then
        assertThatThrownBy(() -> generator.generateExecutionPlan(config))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Pipeline must have at least one stage");
    }
    
    @Test
    void generateExecutionPlan_stageWithNullJobs_skipsStage() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("build");
        stage.setJobs(null);
        config.setStages(Arrays.asList(stage));
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).isEmpty(); // Stage with null jobs is skipped
    }
    
    @Test
    void generateExecutionPlan_circularDependency_throwsException() {
        // Given
        PipelineConfiguration config = createPipelineWithCircularDependency();
        
        // When & Then
        assertThatThrownBy(() -> generator.generateExecutionPlan(config))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Circular dependency detected");
    }
    
    @Test
    void generateExecutionPlan_stageWithEmptyJobs_skipsStage() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage("build", Arrays.asList());
        config.setStages(Arrays.asList(stage));
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).isEmpty(); // Stage with empty jobs is skipped
    }
    
    @Test
    void generateExecutionPlan_jobWithNullName_skipsJob() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Job job = new Job();
        job.setName(null); // null name
        job.setImage("gradle:8.12-jdk21");
        job.setScript(Arrays.asList("echo test"));
        
        Stage stage = new Stage("build", Arrays.asList(job));
        config.setStages(Arrays.asList(stage));
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).hasSize(1);
        assertThat(plan.getStages().get(0).getName()).isEqualTo("build");
        assertThat(plan.getStages().get(0).getJobs()).isEmpty(); // Job with null name is skipped
    }
    
    @Test
    void generateExecutionPlan_jobWithNullNeeds_handlesGracefully() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Job job = createJob("test", "test", "gradle:8.12-jdk21", Arrays.asList("echo test"));
        job.setNeeds(null); // null needs
        
        Stage stage = new Stage("test", Arrays.asList(job));
        config.setStages(Arrays.asList(stage));
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).hasSize(1);
        assertThat(plan.getStages().get(0).getJobs()).hasSize(1);
        assertThat(plan.getStages().get(0).getJobs().get(0).getNeeds()).isEmpty();
    }
    
    @Test
    void generateExecutionPlan_complexDependencies_ordersCorrectly() {
        // Given
        PipelineConfiguration config = createComplexDependencyPipeline();
        
        // When
        ExecutionPlan plan = generator.generateExecutionPlan(config);
        
        // Then
        assertThat(plan).isNotNull();
        assertThat(plan.getStages()).hasSize(1);
        
        List<ExecutionJob> jobs = plan.getStages().get(0).getJobs();
        assertThat(jobs).hasSize(3);
        
        // Check order: job1 (no deps), job2 (depends on job1), job3 (depends on job2)
        assertThat(jobs.get(0).getName()).isEqualTo("job1");
        assertThat(jobs.get(1).getName()).isEqualTo("job2");
        assertThat(jobs.get(2).getName()).isEqualTo("job3");
    }
    
    private PipelineConfiguration createSimplePipeline() {
        PipelineConfiguration config = new PipelineConfiguration();
        
        // Create build stage
        Stage buildStage = new Stage("build", Arrays.asList(
                createJob("compile", "build", "gradle:8.12-jdk21", Arrays.asList("gradle build"))
        ));
        
        // Create test stage
        Stage testStage = new Stage("test", Arrays.asList(
                createJob("test", "test", "gradle:8.12-jdk21", Arrays.asList("gradle test"))
        ));
        
        config.setStages(Arrays.asList(buildStage, testStage));
        return config;
    }
    
    private PipelineConfiguration createPipelineWithDependencies() {
        PipelineConfiguration config = new PipelineConfiguration();
        
        // Create build stage
        Stage buildStage = new Stage("build", Arrays.asList(
                createJob("compile", "build", "gradle:8.12-jdk21", Arrays.asList("gradle build"))
        ));
        
        // Create test stage with dependencies
        Job unitTest = createJob("unit-test", "test", "gradle:8.12-jdk21", Arrays.asList("gradle test"));
        Job integrationTest = createJob("integration-test", "test", "gradle:8.12-jdk21", Arrays.asList("gradle integrationTest"));
        integrationTest.setNeeds(Arrays.asList("unit-test"));
        
        Stage testStage = new Stage("test", Arrays.asList(unitTest, integrationTest));
        
        config.setStages(Arrays.asList(buildStage, testStage));
        return config;
    }
    
    private PipelineConfiguration createComplexDependencyPipeline() {
        PipelineConfiguration config = new PipelineConfiguration();
        
        // Create job1 (no dependencies)
        Job job1 = createJob("job1", "test", "gradle:8.12-jdk21", Arrays.asList("echo job1"));
        
        // Create job2 (depends on job1)
        Job job2 = createJob("job2", "test", "gradle:8.12-jdk21", Arrays.asList("echo job2"));
        job2.setNeeds(Arrays.asList("job1"));
        
        // Create job3 (depends on job2)
        Job job3 = createJob("job3", "test", "gradle:8.12-jdk21", Arrays.asList("echo job3"));
        job3.setNeeds(Arrays.asList("job2"));
        
        Stage testStage = new Stage("test", Arrays.asList(job2, job1, job3)); // out of order
        config.setStages(Arrays.asList(testStage));
        return config;
    }
    
    private PipelineConfiguration createPipelineWithCircularDependency() {
        PipelineConfiguration config = new PipelineConfiguration();
        
        // Create build stage
        Stage buildStage = new Stage("build", Arrays.asList(
                createJob("compile", "build", "gradle:8.12-jdk21", Arrays.asList("gradle build"))
        ));
        
        // Create test stage with circular dependency
        Job jobA = createJob("jobA", "test", "gradle:8.12-jdk21", Arrays.asList("echo A"));
        Job jobB = createJob("jobB", "test", "gradle:8.12-jdk21", Arrays.asList("echo B"));
        
        jobA.setNeeds(Arrays.asList("jobB"));
        jobB.setNeeds(Arrays.asList("jobA"));
        
        Stage testStage = new Stage("test", Arrays.asList(jobA, jobB));
        
        config.setStages(Arrays.asList(buildStage, testStage));
        return config;
    }
    
    private Job createJob(String name, String stage, String image, List<String> script) {
        Job job = new Job();
        job.setName(name);
        job.setStage(stage);
        job.setImage(image);
        job.setScript(script);
        return job;
    }
    
    // Tests for ExecutionPlan class
    @Test
    void executionPlan_constructorWithStages_setsCorrectValues() {
        // Given
        List<ExecutionStage> stages = Arrays.asList(
            new ExecutionStage("build", Arrays.asList()),
            new ExecutionStage("test", Arrays.asList())
        );
        
        // When
        ExecutionPlan plan = new ExecutionPlan(stages);
        
        // Then
        assertThat(plan.getStages()).hasSize(2);
        assertThat(plan.getStages().get(0).getName()).isEqualTo("build");
        assertThat(plan.getStages().get(1).getName()).isEqualTo("test");
        assertThat(plan.isEmpty()).isFalse();
    }
    
    @Test
    void executionPlan_defaultConstructor_createsEmptyPlan() {
        // When
        ExecutionPlan plan = new ExecutionPlan();
        
        // Then
        assertThat(plan.getStages()).isEmpty();
        assertThat(plan.isEmpty()).isTrue();
    }
    
    @Test
    void executionPlan_setStages_updatesStages() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        List<ExecutionStage> newStages = Arrays.asList(
            new ExecutionStage("deploy", Arrays.asList())
        );
        
        // When
        plan.setStages(newStages);
        
        // Then
        assertThat(plan.getStages()).hasSize(1);
        assertThat(plan.getStages().get(0).getName()).isEqualTo("deploy");
        assertThat(plan.isEmpty()).isFalse();
    }
    
    @Test
    void executionPlan_equalsAndHashCode_workCorrectly() {
        // Given
        ExecutionPlan plan1 = new ExecutionPlan(Arrays.asList(
            new ExecutionStage("build", Arrays.asList())
        ));
        ExecutionPlan plan2 = new ExecutionPlan(Arrays.asList(
            new ExecutionStage("build", Arrays.asList())
        ));
        ExecutionPlan plan3 = new ExecutionPlan(Arrays.asList(
            new ExecutionStage("test", Arrays.asList())
        ));
        
        // Then
        assertThat(plan1).isEqualTo(plan2);
        assertThat(plan1.hashCode()).isEqualTo(plan2.hashCode());
        assertThat(plan1).isNotEqualTo(plan3);
        assertThat(plan1).isNotEqualTo(null);
        assertThat(plan1).isNotEqualTo("not a plan");
    }
    
    @Test
    void executionPlan_toString_returnsCorrectFormat() {
        // Given
        ExecutionPlan plan = new ExecutionPlan(Arrays.asList(
            new ExecutionStage("build", Arrays.asList())
        ));

        // When
        String result = plan.toString();

        // Then
        assertThat(result).contains("ExecutionPlan");
        assertThat(result).contains("build");
    }

    @Test
    void executionPlan_setStagesWithNull_handlesGracefully() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();

        // When
        plan.setStages(null);

        // Then
        assertThat(plan.getStages()).isEmpty(); // setStages(null) creates empty ArrayList
        assertThat(plan.isEmpty()).isTrue();
    }

    @Test
    void executionPlan_addStage_updatesEmptyFlag() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage("test", Arrays.asList());

        // When
        plan.addStage(stage);

        // Then
        assertThat(plan.getStages()).hasSize(1);
        assertThat(plan.isEmpty()).isFalse();
    }

    @Test
    void executionPlan_equalsWithNullStages_handlesCorrectly() {
        // Given
        ExecutionPlan plan1 = new ExecutionPlan();
        ExecutionPlan plan2 = new ExecutionPlan();
        plan1.setStages(null);
        plan2.setStages(null);

        // When & Then
        assertThat(plan1).isEqualTo(plan2);
    }
    
    // Tests for ExecutionStage class
    @Test
    void executionStage_constructorWithNameAndJobs_setsCorrectValues() {
        // Given
        List<ExecutionJob> jobs = Arrays.asList(
            new ExecutionJob("job1", "image1", Arrays.asList("echo 1"), Arrays.asList())
        );
        
        // When
        ExecutionStage stage = new ExecutionStage("test", jobs);
        
        // Then
        assertThat(stage.getName()).isEqualTo("test");
        assertThat(stage.getJobs()).hasSize(1);
        assertThat(stage.getJobs().get(0).getName()).isEqualTo("job1");
        assertThat(stage.isEmpty()).isFalse();
    }
    
    @Test
    void executionStage_defaultConstructor_createsEmptyStage() {
        // When
        ExecutionStage stage = new ExecutionStage();
        
        // Then
        assertThat(stage.getName()).isNull();
        assertThat(stage.getJobs()).isEmpty();
        assertThat(stage.isEmpty()).isTrue();
    }
    
    @Test
    void executionStage_setName_updatesName() {
        // Given
        ExecutionStage stage = new ExecutionStage();
        
        // When
        stage.setName("new-stage");
        
        // Then
        assertThat(stage.getName()).isEqualTo("new-stage");
    }
    
    @Test
    void executionStage_setJobs_updatesJobs() {
        // Given
        ExecutionStage stage = new ExecutionStage();
        List<ExecutionJob> newJobs = Arrays.asList(
            new ExecutionJob("job1", "image1", Arrays.asList("echo 1"), Arrays.asList())
        );
        
        // When
        stage.setJobs(newJobs);
        
        // Then
        assertThat(stage.getJobs()).hasSize(1);
        assertThat(stage.getJobs().get(0).getName()).isEqualTo("job1");
        assertThat(stage.isEmpty()).isFalse();
    }
    
    @Test
    void executionStage_equalsAndHashCode_workCorrectly() {
        // Given
        ExecutionStage stage1 = new ExecutionStage("test", Arrays.asList());
        ExecutionStage stage2 = new ExecutionStage("test", Arrays.asList());
        ExecutionStage stage3 = new ExecutionStage("build", Arrays.asList());
        
        // Then
        assertThat(stage1).isEqualTo(stage2);
        assertThat(stage1.hashCode()).isEqualTo(stage2.hashCode());
        assertThat(stage1).isNotEqualTo(stage3);
        assertThat(stage1).isNotEqualTo(null);
        assertThat(stage1).isNotEqualTo("not a stage");
    }
    
    @Test
    void executionStage_toString_returnsCorrectFormat() {
        // Given
        ExecutionStage stage = new ExecutionStage("test", Arrays.asList());
        
        // When
        String result = stage.toString();
        
        // Then
        assertThat(result).contains("ExecutionStage");
        assertThat(result).contains("test");
    }
    
    // Tests for ExecutionJob class
    @Test
    void executionJob_constructorWithAllParameters_setsCorrectValues() {
        // Given
        List<String> script = Arrays.asList("echo test", "gradle build");
        List<String> needs = Arrays.asList("job1", "job2");
        
        // When
        ExecutionJob job = new ExecutionJob("test-job", "gradle:8.12-jdk21", script, needs);
        
        // Then
        assertThat(job.getName()).isEqualTo("test-job");
        assertThat(job.getImage()).isEqualTo("gradle:8.12-jdk21");
        assertThat(job.getScript()).containsExactly("echo test", "gradle build");
        assertThat(job.getNeeds()).containsExactly("job1", "job2");
    }
    
    @Test
    void executionJob_defaultConstructor_createsEmptyJob() {
        // When
        ExecutionJob job = new ExecutionJob();
        
        // Then
        assertThat(job.getName()).isNull();
        assertThat(job.getImage()).isNull();
        assertThat(job.getScript()).isEmpty();
        assertThat(job.getNeeds()).isEmpty();
    }
    
    @Test
    void executionJob_setters_updateValues() {
        // Given
        ExecutionJob job = new ExecutionJob();
        
        // When
        job.setName("new-job");
        job.setImage("new-image");
        job.setScript(Arrays.asList("new script"));
        job.setNeeds(Arrays.asList("dependency"));
        
        // Then
        assertThat(job.getName()).isEqualTo("new-job");
        assertThat(job.getImage()).isEqualTo("new-image");
        assertThat(job.getScript()).containsExactly("new script");
        assertThat(job.getNeeds()).containsExactly("dependency");
    }
    
    @Test
    void executionJob_equalsAndHashCode_workCorrectly() {
        // Given
        ExecutionJob job1 = new ExecutionJob("test", "image", Arrays.asList("script"), Arrays.asList("needs"));
        ExecutionJob job2 = new ExecutionJob("test", "image", Arrays.asList("script"), Arrays.asList("needs"));
        ExecutionJob job3 = new ExecutionJob("different", "image", Arrays.asList("script"), Arrays.asList("needs"));
        
        // Then
        assertThat(job1).isEqualTo(job2);
        assertThat(job1.hashCode()).isEqualTo(job2.hashCode());
        assertThat(job1).isNotEqualTo(job3);
        assertThat(job1).isNotEqualTo(null);
        assertThat(job1).isNotEqualTo("not a job");
    }
    
    @Test
    void executionJob_toString_returnsCorrectFormat() {
        // Given
        ExecutionJob job = new ExecutionJob("test-job", "image", Arrays.asList("script"), Arrays.asList("needs"));

        // When
        String result = job.toString();

        // Then
        assertThat(result).contains("ExecutionJob");
        assertThat(result).contains("test-job");
        assertThat(result).contains("image");
    }

    @Test
    void executionJob_settersWithNullValues_handlesGracefully() {
        // Given
        ExecutionJob job = new ExecutionJob();

        // When
        job.setName(null);
        job.setImage(null);
        job.setScript(null);
        job.setNeeds(null);

        // Then
        assertThat(job.getName()).isNull();
        assertThat(job.getImage()).isNull();
        assertThat(job.getScript()).isEmpty(); // Default constructor initializes empty list
        assertThat(job.getNeeds()).isEmpty(); // Default constructor initializes empty list
    }

    @Test
    void executionJob_equalsWithNullValues_handlesCorrectly() {
        // Given
        ExecutionJob job1 = new ExecutionJob();
        ExecutionJob job2 = new ExecutionJob();

        // When & Then
        assertThat(job1).isEqualTo(job2);
        assertThat(job1).isNotEqualTo(null);
        assertThat(job1).isNotEqualTo("not a job");
    }

    @Test
    void executionJob_hashCodeWithNullValues_returnsConsistentValue() {
        // Given
        ExecutionJob job1 = new ExecutionJob();
        ExecutionJob job2 = new ExecutionJob();

        // When & Then
        assertThat(job1.hashCode()).isEqualTo(job2.hashCode());
    }
}
