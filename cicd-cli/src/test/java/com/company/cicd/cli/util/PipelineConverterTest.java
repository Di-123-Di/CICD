package com.company.cicd.cli.util;

import com.company.cicd.cli.dto.JobExecutionRequest;
import com.company.cicd.common.model.*;
import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.model.ExecutionPlan;
import com.company.cicd.common.model.ExecutionStage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PipelineConverter utility class.
 */
class PipelineConverterTest {

    @Test
    void testConstructor_CanBeInstantiated() {
        // When
        PipelineConverter converter = new PipelineConverter();

        // Then
        assertNotNull(converter);
    }

    @Test
    void testConvertToJobExecutionRequests_WithValidPipelineConfig_ReturnsJobs() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("build");
        
        Job job1 = new Job();
        job1.setName("compile");
        job1.setImage("java:11");
        job1.setScript(Arrays.asList("mvn compile"));
        job1.setNeeds(Arrays.asList());
        
        Job job2 = new Job();
        job2.setName("package");
        job2.setImage("java:11");
        job2.setScript(Arrays.asList("mvn package"));
        job2.setNeeds(Arrays.asList("compile"));
        
        stage.setJobs(Arrays.asList(job1, job2));
        config.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertEquals(2, jobs.size());
        assertEquals("compile", jobs.get(0).getJobName());
        assertEquals("build", jobs.get(0).getStage());
        assertEquals("package", jobs.get(1).getJobName());
    }

    @Test
    void testConvertToJobExecutionRequests_WithNullStages_ReturnsEmptyList() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(null);

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_WithEmptyStages_ReturnsEmptyList() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(new ArrayList<>());

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_WithNullJobsInStage_ReturnsEmptyList() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("build");
        stage.setJobs(null);
        config.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_WithEmptyJobsInStage_ReturnsEmptyList() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("build");
        stage.setJobs(new ArrayList<>());
        config.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_WithMultipleStages() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        
        Stage buildStage = new Stage();
        buildStage.setName("build");
        Job buildJob = new Job();
        buildJob.setName("compile");
        buildJob.setImage("java:11");
        buildJob.setScript(Arrays.asList("mvn compile"));
        buildStage.setJobs(Arrays.asList(buildJob));
        
        Stage testStage = new Stage();
        testStage.setName("test");
        Job testJob = new Job();
        testJob.setName("unit-test");
        testJob.setImage("java:11");
        testJob.setScript(Arrays.asList("mvn test"));
        testStage.setJobs(Arrays.asList(testJob));
        
        config.setStages(Arrays.asList(buildStage, testStage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertEquals(2, jobs.size());
    }

    @Test
    void testConvertToJobExecutionRequests_PreservesJobProperties() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("build");
        
        Job job = new Job();
        job.setName("test-job");
        job.setImage("ubuntu:20.04");
        job.setScript(Arrays.asList("echo 'hello'"));
        job.setNeeds(Arrays.asList("dep1", "dep2"));
        job.setWorkingDirectory("/custom/work");
        
        stage.setJobs(Arrays.asList(job));
        config.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertEquals(1, jobs.size());
        JobExecutionRequest jobRequest = jobs.get(0);
        assertEquals("test-job", jobRequest.getJobName());
        assertEquals("build", jobRequest.getStage());
        assertEquals("ubuntu:20.04", jobRequest.getImage());
        assertEquals("/custom/work", jobRequest.getWorkingDirectory());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithValidPlan_ReturnsJobs() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("build");
        
        ExecutionJob job1 = new ExecutionJob();
        job1.setName("compile");
        job1.setImage("java:11");
        job1.setScript(Arrays.asList("mvn compile"));
        job1.setNeeds(Arrays.asList());
        
        stage.setJobs(Arrays.asList(job1));
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertEquals(1, jobs.size());
        assertEquals("compile", jobs.get(0).getJobName());
        assertEquals("build", jobs.get(0).getStage());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithNullStages_ReturnsEmptyList() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        plan.setStages(null);

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithEmptyStages_ReturnsEmptyList() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        plan.setStages(new ArrayList<>());

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithNullJobsInStage_ReturnsEmptyList() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("build");
        stage.setJobs(null);
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithEmptyJobsInStage_ReturnsEmptyList() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("build");
        stage.setJobs(new ArrayList<>());
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithMultipleStagesAndJobs() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage buildStage = new ExecutionStage();
        buildStage.setName("build");
        ExecutionJob buildJob = new ExecutionJob();
        buildJob.setName("compile");
        buildJob.setImage("java:11");
        buildJob.setScript(Arrays.asList("mvn compile"));
        buildStage.setJobs(Arrays.asList(buildJob));
        
        ExecutionStage deployStage = new ExecutionStage();
        deployStage.setName("deploy");
        ExecutionJob deployJob = new ExecutionJob();
        deployJob.setName("deploy-to-prod");
        deployJob.setImage("kubectl");
        deployJob.setScript(Arrays.asList("kubectl apply"));
        deployStage.setJobs(Arrays.asList(deployJob));
        
        plan.setStages(Arrays.asList(buildStage, deployStage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertEquals(2, jobs.size());
        assertEquals("compile", jobs.get(0).getJobName());
        assertEquals("deploy-to-prod", jobs.get(1).getJobName());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_PreservesJobProperties() {
        // Given
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("test");
        
        ExecutionJob job = new ExecutionJob();
        job.setName("integration-test");
        job.setImage("python:3.9");
        job.setScript(Arrays.asList("pytest ."));
        job.setNeeds(Arrays.asList("setup"));
        
        stage.setJobs(Arrays.asList(job));
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertEquals(1, jobs.size());
        JobExecutionRequest jobRequest = jobs.get(0);
        assertEquals("integration-test", jobRequest.getJobName());
        assertEquals("test", jobRequest.getStage());
        assertEquals("python:3.9", jobRequest.getImage());
        assertEquals(Arrays.asList("setup"), jobRequest.getNeeds());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithMultipleJobsInSingleStage() {
        // Given - Multiple jobs in one stage to test loop iterations
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("build");
        
        ExecutionJob job1 = new ExecutionJob();
        job1.setName("compile");
        job1.setImage("java:11");
        job1.setScript(Arrays.asList("mvn compile"));
        job1.setNeeds(Arrays.asList());
        
        ExecutionJob job2 = new ExecutionJob();
        job2.setName("test-compile");
        job2.setImage("java:11");
        job2.setScript(Arrays.asList("mvn test-compile"));
        job2.setNeeds(Arrays.asList());
        
        ExecutionJob job3 = new ExecutionJob();
        job3.setName("package");
        job3.setImage("java:11");
        job3.setScript(Arrays.asList("mvn package"));
        job3.setNeeds(Arrays.asList("compile", "test-compile"));
        
        stage.setJobs(Arrays.asList(job1, job2, job3));
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertEquals(3, jobs.size());
        assertEquals("compile", jobs.get(0).getJobName());
        assertEquals("test-compile", jobs.get(1).getJobName());
        assertEquals("package", jobs.get(2).getJobName());
        assertEquals("build", jobs.get(0).getStage());
        assertEquals("build", jobs.get(1).getStage());
        assertEquals("build", jobs.get(2).getStage());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithStagesContainingNullAndValidJobs() {
        // Given - One stage with null jobs, one with valid jobs
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage emptyStage = new ExecutionStage();
        emptyStage.setName("empty");
        emptyStage.setJobs(null);
        
        ExecutionStage validStage = new ExecutionStage();
        validStage.setName("valid");
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("ubuntu");
        job.setScript(Arrays.asList("echo test"));
        validStage.setJobs(Arrays.asList(job));
        
        plan.setStages(Arrays.asList(emptyStage, validStage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then - Should only include jobs from valid stage
        assertEquals(1, jobs.size());
        assertEquals("test-job", jobs.get(0).getJobName());
        assertEquals("valid", jobs.get(0).getStage());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithMultipleStagesNullAndEmptyJobs() {
        // Given - Multiple stages with different null/empty states
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage stage1 = new ExecutionStage();
        stage1.setName("stage1");
        stage1.setJobs(null);
        
        ExecutionStage stage2 = new ExecutionStage();
        stage2.setName("stage2");
        stage2.setJobs(new ArrayList<>());
        
        ExecutionStage stage3 = new ExecutionStage();
        stage3.setName("stage3");
        ExecutionJob job3 = new ExecutionJob();
        job3.setName("job3");
        job3.setImage("alpine");
        job3.setScript(Arrays.asList("echo job3"));
        stage3.setJobs(Arrays.asList(job3));
        
        ExecutionStage stage4 = new ExecutionStage();
        stage4.setName("stage4");
        ExecutionJob job4a = new ExecutionJob();
        job4a.setName("job4a");
        job4a.setImage("alpine");
        job4a.setScript(Arrays.asList("echo job4a"));
        ExecutionJob job4b = new ExecutionJob();
        job4b.setName("job4b");
        job4b.setImage("alpine");
        job4b.setScript(Arrays.asList("echo job4b"));
        stage4.setJobs(Arrays.asList(job4a, job4b));
        
        plan.setStages(Arrays.asList(stage1, stage2, stage3, stage4));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then - Should include jobs from stage3 and stage4
        assertEquals(3, jobs.size());
        assertEquals("job3", jobs.get(0).getJobName());
        assertEquals("job4a", jobs.get(1).getJobName());
        assertEquals("job4b", jobs.get(2).getJobName());
    }

    @Test
    void testConvertToJobExecutionRequests_WithSingleJob() {
        // Given - Single job in single stage to test minimal execution
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("single");
        
        Job job = new Job();
        job.setName("single-job");
        job.setImage("alpine");
        job.setScript(Arrays.asList("echo single"));
        
        stage.setJobs(Arrays.asList(job));
        config.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertEquals(1, jobs.size());
        assertEquals("single-job", jobs.get(0).getJobName());
        assertEquals("single", jobs.get(0).getStage());
    }

    @Test
    void testConvertToJobExecutionRequests_WithMultipleJobsInSingleStage_AllScenarios() {
        // Given - Single stage with multiple jobs to test all loop iterations
        PipelineConfiguration config = new PipelineConfiguration();
        Stage stage = new Stage();
        stage.setName("all-jobs");
        
        List<Job> jobList = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Job job = new Job();
            job.setName("job" + i);
            job.setImage("alpine");
            job.setScript(Arrays.asList("echo job" + i));
            jobList.add(job);
        }
        
        stage.setJobs(jobList);
        config.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertEquals(5, jobs.size());
        for (int i = 0; i < 5; i++) {
            assertEquals("job" + i, jobs.get(i).getJobName());
            assertEquals("all-jobs", jobs.get(i).getStage());
        }
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithSingleJobInSingleStage() {
        // Given - Minimal execution plan
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("minimal");
        
        ExecutionJob job = new ExecutionJob();
        job.setName("minimal-job");
        job.setImage("alpine");
        job.setScript(Arrays.asList("echo minimal"));
        
        stage.setJobs(Arrays.asList(job));
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertEquals(1, jobs.size());
        assertEquals("minimal-job", jobs.get(0).getJobName());
        assertEquals("minimal", jobs.get(0).getStage());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithMultipleJobs_MaxIterations() {
        // Given - Large number of jobs to test loop boundary conditions
        ExecutionPlan plan = new ExecutionPlan();
        ExecutionStage stage = new ExecutionStage();
        stage.setName("max-jobs");
        
        List<ExecutionJob> jobList = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ExecutionJob job = new ExecutionJob();
            job.setName("maxjob" + i);
            job.setImage("alpine");
            job.setScript(Arrays.asList("echo job" + i));
            jobList.add(job);
        }
        
        stage.setJobs(jobList);
        plan.setStages(Arrays.asList(stage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertEquals(10, jobs.size());
        for (int i = 0; i < 10; i++) {
            assertEquals("maxjob" + i, jobs.get(i).getJobName());
            assertEquals("max-jobs", jobs.get(i).getStage());
        }
    }

    @Test
    void testConvertExecutionPlanToJobRequests_EmptyListsNotAddingJobs() {
        // Given - Stages with empty jobs lists
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage stage1 = new ExecutionStage();
        stage1.setName("stage1");
        stage1.setJobs(new ArrayList<>());
        
        ExecutionStage stage2 = new ExecutionStage();
        stage2.setName("stage2");
        stage2.setJobs(new ArrayList<>());
        
        plan.setStages(Arrays.asList(stage1, stage2));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_EmptyJobsLists() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        
        Stage stage1 = new Stage();
        stage1.setName("stage1");
        stage1.setJobs(new ArrayList<>());
        
        Stage stage2 = new Stage();
        stage2.setName("stage2");
        stage2.setJobs(new ArrayList<>());
        
        config.setStages(Arrays.asList(stage1, stage2));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_WithStagesContainingBothNullAndValidJobs() {
        // Given - Mixed stages with null and valid jobs
        PipelineConfiguration config = new PipelineConfiguration();
        
        Stage nullJobsStage = new Stage();
        nullJobsStage.setName("null-jobs");
        nullJobsStage.setJobs(null);
        
        Stage validStage = new Stage();
        validStage.setName("valid");
        Job job = new Job();
        job.setName("valid-job");
        job.setImage("alpine");
        job.setScript(Arrays.asList("echo valid"));
        validStage.setJobs(Arrays.asList(job));
        
        config.setStages(Arrays.asList(nullJobsStage, validStage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then - Should only include jobs from valid stage
        assertEquals(1, jobs.size());
        assertEquals("valid-job", jobs.get(0).getJobName());
        assertEquals("valid", jobs.get(0).getStage());
    }

    @Test
    void testConvertToJobExecutionRequests_AllStagesHaveValidJobs() {
        // Given - All stages have valid jobs (no null or empty)
        PipelineConfiguration config = new PipelineConfiguration();
        
        Stage stage1 = new Stage();
        stage1.setName("build");
        Job job1 = new Job();
        job1.setName("build-job");
        job1.setImage("maven");
        job1.setScript(Arrays.asList("mvn build"));
        stage1.setJobs(Arrays.asList(job1));
        
        Stage stage2 = new Stage();
        stage2.setName("test");
        Job job2 = new Job();
        job2.setName("test-job");
        job2.setImage("maven");
        job2.setScript(Arrays.asList("mvn test"));
        stage2.setJobs(Arrays.asList(job2));
        
        Stage stage3 = new Stage();
        stage3.setName("deploy");
        Job job3 = new Job();
        job3.setName("deploy-job");
        job3.setImage("kubectl");
        job3.setScript(Arrays.asList("kubectl deploy"));
        stage3.setJobs(Arrays.asList(job3));
        
        config.setStages(Arrays.asList(stage1, stage2, stage3));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(config);

        // Then
        assertEquals(3, jobs.size());
        assertEquals("build-job", jobs.get(0).getJobName());
        assertEquals("test-job", jobs.get(1).getJobName());
        assertEquals("deploy-job", jobs.get(2).getJobName());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_AllStagesHaveValidJobs() {
        // Given - All stages have valid jobs
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage stage1 = new ExecutionStage();
        stage1.setName("stage1");
        ExecutionJob job1 = new ExecutionJob();
        job1.setName("job1");
        job1.setImage("alpine");
        job1.setScript(Arrays.asList("echo 1"));
        stage1.setJobs(Arrays.asList(job1));
        
        ExecutionStage stage2 = new ExecutionStage();
        stage2.setName("stage2");
        ExecutionJob job2 = new ExecutionJob();
        job2.setName("job2");
        job2.setImage("alpine");
        job2.setScript(Arrays.asList("echo 2"));
        stage2.setJobs(Arrays.asList(job2));
        
        ExecutionStage stage3 = new ExecutionStage();
        stage3.setName("stage3");
        ExecutionJob job3 = new ExecutionJob();
        job3.setName("job3");
        job3.setImage("alpine");
        job3.setScript(Arrays.asList("echo 3"));
        stage3.setJobs(Arrays.asList(job3));
        
        plan.setStages(Arrays.asList(stage1, stage2, stage3));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then
        assertEquals(3, jobs.size());
        assertEquals("job1", jobs.get(0).getJobName());
        assertEquals("job2", jobs.get(1).getJobName());
        assertEquals("job3", jobs.get(2).getJobName());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_FirstAndMiddleAndLastStageJobs() {
        // Given - Test first, middle, and last iterations
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage firstStage = new ExecutionStage();
        firstStage.setName("first");
        ExecutionJob firstJob = new ExecutionJob();
        firstJob.setName("first-job");
        firstJob.setImage("alpine");
        firstJob.setScript(Arrays.asList("echo first"));
        firstStage.setJobs(Arrays.asList(firstJob));
        
        ExecutionStage middleStage = new ExecutionStage();
        middleStage.setName("middle");
        ExecutionJob middleJob = new ExecutionJob();
        middleJob.setName("middle-job");
        middleJob.setImage("alpine");
        middleJob.setScript(Arrays.asList("echo middle"));
        middleStage.setJobs(Arrays.asList(middleJob));
        
        ExecutionStage lastStage = new ExecutionStage();
        lastStage.setName("last");
        ExecutionJob lastJob = new ExecutionJob();
        lastJob.setName("last-job");
        lastJob.setImage("alpine");
        lastJob.setScript(Arrays.asList("echo last"));
        lastStage.setJobs(Arrays.asList(lastJob));
        
        plan.setStages(Arrays.asList(firstStage, middleStage, lastStage));

        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);

        // Then - Should process all three stages
        assertEquals(3, jobs.size());
        assertEquals("first-job", jobs.get(0).getJobName());
        assertEquals("middle-job", jobs.get(1).getJobName());
        assertEquals("last-job", jobs.get(2).getJobName());
    }

    @Test
    void testConvertToJobExecutionRequests_WithStagesNull() {
        // Given - pipelineConfig with stages = null
        PipelineConfiguration pipelineConfig = new PipelineConfiguration();
        pipelineConfig.setName("test-pipeline");
        pipelineConfig.setStages(null);
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(pipelineConfig);
        
        // Then - Should return empty list (covers getStages() == null branch)
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithStagesNull() {
        // Given - executionPlan with stages = null
        ExecutionPlan plan = new ExecutionPlan();
        plan.setStages(null);
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);
        
        // Then - Should return empty list (covers getStages() == null branch)
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_WithStageHavingNullJobs() {
        // Given - executionPlan with a stage that has null jobs
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage stage = new ExecutionStage();
        stage.setName("test-stage");
        stage.setJobs(null);  // Null jobs
        
        plan.setStages(Arrays.asList(stage));
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);
        
        // Then - Should skip stage with null jobs (covers stage.getJobs() == null)
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_WithStageHavingNullJobs() {
        // Given - pipelineConfig with a stage that has null jobs
        PipelineConfiguration pipelineConfig = new PipelineConfiguration();
        pipelineConfig.setName("test-pipeline");
        
        com.company.cicd.common.model.Stage stage = new com.company.cicd.common.model.Stage();
        stage.setName("test-stage");
        stage.setJobs(null);  // Null jobs
        
        pipelineConfig.setStages(Arrays.asList(stage));
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(pipelineConfig);
        
        // Then - Should skip stage with null jobs (covers stage.getJobs() == null)
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_MultipleStagesWithNullAndValidJobs() {
        // Given - Mix of stages with null and valid jobs to cover boundary conditions
        ExecutionPlan plan = new ExecutionPlan();
        
        // Stage 1: null jobs (should skip)
        ExecutionStage stage1 = new ExecutionStage();
        stage1.setName("stage1");
        stage1.setJobs(null);
        
        // Stage 2: valid jobs
        ExecutionStage stage2 = new ExecutionStage();
        stage2.setName("stage2");
        ExecutionJob job2 = new ExecutionJob();
        job2.setName("job2");
        job2.setImage("alpine");
        job2.setScript(Arrays.asList("echo 2"));
        stage2.setJobs(Arrays.asList(job2));
        
        // Stage 3: null jobs again
        ExecutionStage stage3 = new ExecutionStage();
        stage3.setName("stage3");
        stage3.setJobs(null);
        
        plan.setStages(Arrays.asList(stage1, stage2, stage3));
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);
        
        // Then - Should only process stage2
        assertEquals(1, jobs.size());
        assertEquals("job2", jobs.get(0).getJobName());
    }

    @Test
    void testConvertToJobExecutionRequests_EmptyPipelineConfig() {
        // Given - Empty pipeline configuration
        PipelineConfiguration pipelineConfig = new PipelineConfiguration();
        pipelineConfig.setName("empty-pipeline");
        pipelineConfig.setStages(new ArrayList<>());  // Empty list, not null
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(pipelineConfig);
        
        // Then - Should return empty list
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_EmptyExecutionPlan() {
        // Given - Empty execution plan
        ExecutionPlan plan = new ExecutionPlan();
        plan.setStages(new ArrayList<>());  // Empty list, not null
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);
        
        // Then - Should return empty list
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertExecutionPlanToJobRequests_StagesWithEmptyJobs() {
        // Given - Stage with empty jobs list (not null)
        ExecutionPlan plan = new ExecutionPlan();
        
        ExecutionStage stage = new ExecutionStage();
        stage.setName("test-stage");
        stage.setJobs(new ArrayList<>());  // Empty list, not null
        
        plan.setStages(Arrays.asList(stage));
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertExecutionPlanToJobRequests(plan);
        
        // Then - Should return empty list (empty list != null, so loop executes but adds nothing)
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }

    @Test
    void testConvertToJobExecutionRequests_StagesWithEmptyJobs() {
        // Given - Stage with empty jobs list
        PipelineConfiguration pipelineConfig = new PipelineConfiguration();
        pipelineConfig.setName("test-pipeline");
        
        com.company.cicd.common.model.Stage stage = new com.company.cicd.common.model.Stage();
        stage.setName("test-stage");
        stage.setJobs(new ArrayList<>());  // Empty list, not null
        
        pipelineConfig.setStages(Arrays.asList(stage));
        
        // When
        List<JobExecutionRequest> jobs = PipelineConverter.convertToJobExecutionRequests(pipelineConfig);
        
        // Then - Should return empty list
        assertNotNull(jobs);
        assertTrue(jobs.isEmpty());
    }
}

