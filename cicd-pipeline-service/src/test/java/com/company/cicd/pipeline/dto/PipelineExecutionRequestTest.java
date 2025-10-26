package com.company.cicd.pipeline.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PipelineExecutionRequestTest {

    @Test
    void defaultConstructor_ShouldInitializeWithDefaults() {
        // When
        PipelineExecutionRequest request = new PipelineExecutionRequest();

        // Then
        assertThat(request.getPipelineName()).isNull();
        assertThat(request.getPipelineDescription()).isNull();
        assertThat(request.getJobs()).isNull();
        assertThat(request.getRequestedAt()).isNotNull();
        assertThat(request.getWorkingDirectory()).isNull();
        assertThat(request.getRepositoryType()).isNull();
    }

    @Test
    void parameterizedConstructor_WithValidData_ShouldSetFields() {
        // Given
        String pipelineName = "Test Pipeline";
        String pipelineDescription = "A test pipeline";
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        JobExecutionRequest job2 = new JobExecutionRequest();
        job2.setJobId("job-2");
        List<JobExecutionRequest> jobs = Arrays.asList(job1, job2);

        // When
        PipelineExecutionRequest request = new PipelineExecutionRequest(pipelineName, pipelineDescription, jobs);

        // Then
        assertThat(request.getPipelineName()).isEqualTo(pipelineName);
        assertThat(request.getPipelineDescription()).isEqualTo(pipelineDescription);
        assertThat(request.getJobs()).isNotSameAs(jobs);
        assertThat(request.getJobs()).hasSameSizeAs(jobs);
        assertThat(request.getRequestedAt()).isNotNull();
    }

    @Test
    void parameterizedConstructor_WithNullJobs_ShouldSetJobsToNull() {
        // Given
        String pipelineName = "Test Pipeline";
        String pipelineDescription = "A test pipeline";

        // When
        PipelineExecutionRequest request = new PipelineExecutionRequest(pipelineName, pipelineDescription, null);

        // Then
        assertThat(request.getPipelineName()).isEqualTo(pipelineName);
        assertThat(request.getPipelineDescription()).isEqualTo(pipelineDescription);
        assertThat(request.getJobs()).isNull();
    }

    @Test
    void getJobs_WithNullJobs_ShouldReturnNull() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setJobs(null);

        // When
        List<JobExecutionRequest> result = request.getJobs();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getJobs_WithNonNullJobs_ShouldReturnDefensiveCopy() {
        // Given
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> originalJobs = Arrays.asList(job1);
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setJobs(originalJobs);

        // When
        List<JobExecutionRequest> result = request.getJobs();

        // Then
        assertThat(result).isNotSameAs(originalJobs);
        assertThat(result).hasSameSizeAs(originalJobs);
    }

    @Test
    void setJobs_WithNull_ShouldSetToNull() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setJobs(Arrays.asList(new JobExecutionRequest()));

        // When
        request.setJobs(null);

        // Then
        assertThat(request.getJobs()).isNull();
    }

    @Test
    void setJobs_WithNonNull_ShouldCreateDefensiveCopy() {
        // Given
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> originalJobs = Arrays.asList(job1);
        PipelineExecutionRequest request = new PipelineExecutionRequest();

        // When
        request.setJobs(originalJobs);

        // Then
        assertThat(request.getJobs()).isNotSameAs(originalJobs);
        assertThat(request.getJobs()).hasSameSizeAs(originalJobs);
    }

    @Test
    void settersAndGetters_ShouldWorkCorrectly() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        LocalDateTime now = LocalDateTime.now();
        String pipelineName = "Test Pipeline";
        String pipelineDescription = "A test pipeline";
        String workingDirectory = "/tmp/test";
        PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.GITHUB;

        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> jobs = Arrays.asList(job1);

        // When
        request.setPipelineName(pipelineName);
        request.setPipelineDescription(pipelineDescription);
        request.setJobs(jobs);
        request.setRequestedAt(now);
        request.setWorkingDirectory(workingDirectory);
        request.setRepositoryType(repositoryType);

        // Then
        assertThat(request.getPipelineName()).isEqualTo(pipelineName);
        assertThat(request.getPipelineDescription()).isEqualTo(pipelineDescription);
        assertThat(request.getJobs()).isNotSameAs(jobs);
        assertThat(request.getJobs()).hasSameSizeAs(jobs);
        assertThat(request.getRequestedAt()).isEqualTo(now);
        assertThat(request.getWorkingDirectory()).isEqualTo(workingDirectory);
        assertThat(request.getRepositoryType()).isEqualTo(repositoryType);
    }

    @Test
    void equals_WithSameObject_ShouldReturnTrue() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest("Test Pipeline", "Description", null);

        // When & Then
        assertThat(request.equals(request)).isTrue();
    }

    @Test
    void equals_WithNull_ShouldReturnFalse() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest("Test Pipeline", "Description", null);

        // When & Then
        assertThat(request.equals(null)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    void equals_WithDifferentClass_ShouldReturnFalse() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest("Test Pipeline", "Description", null);
        String other = "not a PipelineExecutionRequest";

        // When & Then
        assertThat(request.equals(other)).isFalse();
    }

    @Test
    void equals_WithEqualObjects_ShouldReturnTrue() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> jobs = Arrays.asList(job1);

        PipelineExecutionRequest request1 = new PipelineExecutionRequest();
        request1.setPipelineName("Test Pipeline");
        request1.setPipelineDescription("Description");
        request1.setJobs(jobs);
        request1.setRequestedAt(now);
        request1.setWorkingDirectory("/tmp/test");

        PipelineExecutionRequest request2 = new PipelineExecutionRequest();
        request2.setPipelineName("Test Pipeline");
        request2.setPipelineDescription("Description");
        request2.setJobs(jobs);
        request2.setRequestedAt(now);
        request2.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThat(request1.equals(request2)).isTrue();
    }

    @Test
    void equals_WithDifferentPipelineName_ShouldReturnFalse() {
        // Given
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("Pipeline 1", "Description", null);
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("Pipeline 2", "Description", null);

        // When & Then
        assertThat(request1.equals(request2)).isFalse();
    }

    @Test
    void equals_WithDifferentJobs_ShouldReturnFalse() {
        // Given
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        JobExecutionRequest job2 = new JobExecutionRequest();
        job2.setJobId("job-2");

        PipelineExecutionRequest request1 = new PipelineExecutionRequest("Test Pipeline", "Description", Arrays.asList(job1));
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("Test Pipeline", "Description", Arrays.asList(job2));

        // When & Then
        assertThat(request1.equals(request2)).isFalse();
    }

    @Test
    void hashCode_WithEqualObjects_ShouldReturnSameHashCode() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> jobs = Arrays.asList(job1);

        PipelineExecutionRequest request1 = new PipelineExecutionRequest();
        request1.setPipelineName("Test Pipeline");
        request1.setPipelineDescription("Description");
        request1.setJobs(jobs);
        request1.setRequestedAt(now);
        request1.setWorkingDirectory("/tmp/test");

        PipelineExecutionRequest request2 = new PipelineExecutionRequest();
        request2.setPipelineName("Test Pipeline");
        request2.setPipelineDescription("Description");
        request2.setJobs(jobs);
        request2.setRequestedAt(now);
        request2.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThat(request1.hashCode()).isEqualTo(request2.hashCode());
    }

    @Test
    void hashCode_WithDifferentObjects_ShouldReturnDifferentHashCodes() {
        // Given
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("Pipeline 1", "Description", null);
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("Pipeline 2", "Description", null);

        // When & Then
        assertThat(request1.hashCode()).isNotEqualTo(request2.hashCode());
    }

    @Test
    void toString_ShouldContainAllFields() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("Test Pipeline");
        request.setPipelineDescription("A test pipeline");
        request.setRequestedAt(now);
        request.setWorkingDirectory("/tmp/test");

        // When
        String result = request.toString();

        // Then
        assertThat(result).contains("Test Pipeline");
        assertThat(result).contains("A test pipeline");
        assertThat(result).contains("/tmp/test");
    }

    @Test
    void repositoryTypeEnum_ShouldHaveAllExpectedValues() {
        // When & Then
        assertThat(PipelineExecutionRequest.RepositoryType.values()).containsExactly(
                PipelineExecutionRequest.RepositoryType.LOCAL,
                PipelineExecutionRequest.RepositoryType.GITHUB
        );
    }

    @Test
    void repositoryTypeEnum_ValueOf_ShouldWorkCorrectly() {
        // When & Then
        assertThat(PipelineExecutionRequest.RepositoryType.valueOf("LOCAL")).isEqualTo(PipelineExecutionRequest.RepositoryType.LOCAL);
        assertThat(PipelineExecutionRequest.RepositoryType.valueOf("GITHUB")).isEqualTo(PipelineExecutionRequest.RepositoryType.GITHUB);
    }

    @Test
    void repositoryType_GetterAndSetter_ShouldWorkCorrectly() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();

        // When
        request.setRepositoryType(PipelineExecutionRequest.RepositoryType.GITHUB);

        // Then
        assertThat(request.getRepositoryType()).isEqualTo(PipelineExecutionRequest.RepositoryType.GITHUB);
    }

    @Test
    void repositoryType_WithNull_ShouldWorkCorrectly() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setRepositoryType(PipelineExecutionRequest.RepositoryType.GITHUB);

        // When
        request.setRepositoryType(null);

        // Then
        assertThat(request.getRepositoryType()).isNull();
    }
}
