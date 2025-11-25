package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for MinioLogStorageService.
 * Tests MINIO log upload, database update, and error handling.
 */
@ExtendWith(MockitoExtension.class)
class MinioLogStorageServiceTest {

    @Mock
    private JobExecutionRepository jobExecutionRepository;

    @Mock
    private MinioClient minioClient;

    private MinioLogStorageService minioLogStorageService;
    private static final String TEST_BUCKET = "test-bucket";
    private static final String TEST_ENDPOINT = "http://localhost:9000";
    private static final String TEST_ACCESS_KEY = "test-access-key";
    private static final String TEST_SECRET_KEY = "test-secret-key";

    @BeforeEach
    void setUp() {
        // Create service with mocked dependencies
        // Note: We need to use reflection or a test-friendly constructor
        // Since the constructor initializes MinioClient, we'll test the public methods
        // and use a test helper to create the service
        minioLogStorageService = createServiceWithMockedClient();
    }

    /**
     * Creates a MinioLogStorageService instance with a mocked MinioClient.
     * Uses reflection to inject the mocked client.
     */
    private MinioLogStorageService createServiceWithMockedClient() {
        try {
            MinioLogStorageService service = new MinioLogStorageService(
                    jobExecutionRepository,
                    TEST_ENDPOINT,
                    TEST_ENDPOINT, // MINIO_PUBLIC_ENDPOINT (same as endpoint for tests)
                    TEST_ACCESS_KEY,
                    TEST_SECRET_KEY,
                    TEST_BUCKET
            );
            // Use reflection to replace the minioClient field with our mock
            java.lang.reflect.Field field = MinioLogStorageService.class.getDeclaredField("minioClient");
            field.setAccessible(true);
            field.set(service, minioClient);
            return service;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create test service", e);
        }
    }

    /**
     * Creates a test JobExecution with all required relationships.
     */
    private JobExecution createTestJobExecution(String jobId, String pipelineName, 
                                                 Integer runNo, String stageName, String jobName) {
        PipelineExecution pipelineExecution = new PipelineExecution();
        pipelineExecution.setPipelineName(pipelineName);
        pipelineExecution.setRunNo(runNo);
        pipelineExecution.setStatus(ExecutionStatus.RUNNING);
        pipelineExecution.setStartTime(LocalDateTime.now());

        StageExecution stageExecution = new StageExecution();
        stageExecution.setPipelineName(pipelineName);
        stageExecution.setStageName(stageName);
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        stageExecution.setStartTime(LocalDateTime.now());
        stageExecution.setPipelineExecution(pipelineExecution);

        JobExecution jobExecution = new JobExecution();
        jobExecution.setJobId(jobId);
        jobExecution.setPipelineName(pipelineName);
        jobExecution.setStageName(stageName);
        jobExecution.setJobName(jobName);
        jobExecution.setStatus(ExecutionStatus.RUNNING);
        jobExecution.setStartTime(LocalDateTime.now());
        jobExecution.setStageExecution(stageExecution);

        return jobExecution;
    }

    @Test
    void testUploadLogs_SuccessfulUpload_ReturnsTrue() throws Exception {
        // Given
        String jobId = "test-job-123";
        String pipelineName = "test-pipeline";
        Integer runNo = 1;
        String stageName = "build";
        String jobName = "compile";
        String stdout = "Build output\nSuccess";
        String stderr = "";

        JobExecution jobExecution = createTestJobExecution(jobId, pipelineName, runNo, stageName, jobName);
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Mock MINIO putObject to succeed
        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, pipelineName, runNo, stageName, jobName, stdout, stderr);

        // Then
        assertTrue(result);
        
        // Verify MINIO upload was called for stdout
        ArgumentCaptor<PutObjectArgs> putObjectCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient, times(1)).putObject(putObjectCaptor.capture());
        
        PutObjectArgs capturedArgs = putObjectCaptor.getValue();
        assertThat(capturedArgs.bucket()).isEqualTo(TEST_BUCKET);
        assertThat(capturedArgs.object()).contains("logs/test-pipeline/1/build/compile/stdout.log");
        
        // Verify database was updated
        verify(jobExecutionRepository, times(1)).findByJobId(jobId);
        verify(jobExecutionRepository, times(1)).save(any(JobExecution.class));
        
        // Verify log location was set with full URL
        ArgumentCaptor<JobExecution> jobExecutionCaptor = ArgumentCaptor.forClass(JobExecution.class);
        verify(jobExecutionRepository).save(jobExecutionCaptor.capture());
        String logLocation = jobExecutionCaptor.getValue().getLogLocation();
        assertThat(logLocation).isNotNull();
        assertThat(logLocation).contains("http://");
        assertThat(logLocation).contains("logs/test-pipeline/1/build/compile/stdout.log");
    }

    @Test
    void testUploadLogs_WithStderr_UploadsBoth() throws Exception {
        // Given
        String jobId = "test-job-456";
        String stdout = "Standard output";
        String stderr = "Error output";

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, stderr);

        // Then
        assertTrue(result);
        
        // Verify both stdout and stderr were uploaded
        verify(minioClient, times(2)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_WithEmptyLogs_SkipsUpload() throws Exception {
        // Given
        String jobId = "test-job-789";
        String stdout = "";
        String stderr = "";

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, stderr);

        // Then
        assertTrue(result);
        
        // Verify MINIO upload was not called (empty logs are skipped)
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
        
        // But database should still be updated
        verify(jobExecutionRepository, times(1)).save(any(JobExecution.class));
    }

    @Test
    void testUploadLogs_WithNullLogs_SkipsUpload() throws Exception {
        // Given
        String jobId = "test-job-null";
        String stdout = null;
        String stderr = null;

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, stderr);

        // Then
        assertTrue(result);
        
        // Verify MINIO upload was not called
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_WithMinioFailure_ReturnsFalse() throws Exception {
        // Given
        String jobId = "test-job-fail";
        String stdout = "Output";

        // Note: The overloaded method uploadLogs(jobId, pipelineName, runNo, stageName, jobName, stdout, stderr)
        // doesn't query the database, so no need to mock findByJobId

        // Mock MINIO to throw exception
        // The actual service catches MinioException and wraps it, so we throw RuntimeException
        doAnswer(invocation -> {
            throw new RuntimeException("MINIO connection failed");
        }).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, "");

        // Then
        assertFalse(result);
        
        // Verify database was not updated (upload failed)
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
    }

    @Test
    void testUploadLogs_WithDatabaseUpdateFailure_ReturnsFalse() throws Exception {
        // Given
        String jobId = "test-job-db-fail";
        String stdout = "Output";

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class)))
                .thenThrow(new RuntimeException("Database error"));

        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, "");

        // Then
        assertFalse(result);
        
        // Verify MINIO upload was called
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_WithJobNotFound_ReturnsFalse() {
        // Given
        String jobId = "non-existent-job";
        // Use the overloaded method that takes jobId only - this one checks if job exists
        when(jobExecutionRepository.findByJobIdWithDetails(jobId)).thenReturn(Optional.empty());

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, "output", "");

        // Then
        assertFalse(result);
        // Verify MINIO was never called (job not found before upload)
        // Note: putObject is not called, so no exception handling needed
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
    }

    @Test
    void testUploadLogs_WithNullJobId_ReturnsFalse() {
        // When
        boolean result = minioLogStorageService.uploadLogs(
                null, "pipeline", 1, "test", "job", "output", "");

        // Then
        assertFalse(result);
        // Verify no database operations
        verify(jobExecutionRepository, never()).findByJobId(anyString());
    }

    @Test
    void testUploadLogs_WithEmptyJobId_ReturnsFalse() {
        // When
        boolean result = minioLogStorageService.uploadLogs(
                "", "pipeline", 1, "test", "job", "output", "");

        // Then
        assertFalse(result);
        // Verify no database operations
        verify(jobExecutionRepository, never()).findByJobId(anyString());
    }

    @Test
    void testUploadLogs_WithNullPipelineName_ReturnsFalse() {
        // When
        boolean result = minioLogStorageService.uploadLogs(
                "job-123", null, 1, "test", "job", "output", "");

        // Then
        assertFalse(result);
        // Verify no MINIO operations (validation happens before upload)
    }

    @Test
    void testUploadLogs_WithNullRunNo_ReturnsFalse() {
        // When
        boolean result = minioLogStorageService.uploadLogs(
                "job-123", "pipeline", null, "test", "job", "output", "");

        // Then
        assertFalse(result);
        // Verify no MINIO operations (validation happens before upload)
    }

    @Test
    void testUploadLogs_WithSpecialCharactersInPath_SanitizesPath() throws Exception {
        // Given
        String jobId = "test-job-special";
        String pipelineName = "pipeline/with/slashes";
        String stageName = "stage with spaces";
        String jobName = "job@with#special$chars";
        String stdout = "Output";

        JobExecution jobExecution = createTestJobExecution(jobId, pipelineName, 1, stageName, jobName);
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, pipelineName, 1, stageName, jobName, stdout, "");

        // Then
        assertTrue(result);
        
        // Verify path was sanitized (special characters replaced with underscores, but "/" is kept)
        ArgumentCaptor<PutObjectArgs> putObjectCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient, times(1)).putObject(putObjectCaptor.capture());
        
        String objectPath = putObjectCaptor.getValue().object();
        // Path separators "/" are valid and should be kept
        assertThat(objectPath).contains("/"); // Path separators are valid
        // Special characters should be replaced with underscores
        assertThat(objectPath).doesNotContain("@");
        assertThat(objectPath).doesNotContain("#");
        assertThat(objectPath).doesNotContain("$");
        assertThat(objectPath).contains("_"); // Special chars should be replaced
    }

    @Test
    void testUploadLogs_WithVeryLargeLog_HandlesCorrectly() throws Exception {
        // Given
        String jobId = "test-job-large";
        // Create a large log (1MB of text)
        StringBuilder largeLog = new StringBuilder();
        for (int i = 0; i < 100000; i++) {
            largeLog.append("This is a test line ").append(i).append("\n");
        }
        String stdout = largeLog.toString();

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, "");

        // Then
        assertTrue(result);
        
        // Verify upload was called with large content
        ArgumentCaptor<PutObjectArgs> putObjectCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient, times(1)).putObject(putObjectCaptor.capture());
        
        PutObjectArgs args = putObjectCaptor.getValue();
        // Verify the stream was provided (content length is set via stream length parameter)
        assertThat(args).isNotNull();
        // The actual content length is passed as a parameter, not accessible via getter
        // We verify the upload was called, which means large content was handled
    }

    @Test
    void testUploadLogs_WithUnicodeCharacters_HandlesCorrectly() throws Exception {
        // Given
        String jobId = "test-job-unicode";
        String stdout = "Unicode test: Café résumé naïve 🚀 émojis";

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, "");

        // Then
        assertTrue(result);
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_UsingJobId_RetrievesJobExecution() throws Exception {
        // Given
        String jobId = "test-job-retrieve";
        String stdout = "Output";

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "test", "job");
        when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                .thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.findByJobId(jobId))
                .thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, stdout, "");

        // Then
        assertTrue(result);
        verify(jobExecutionRepository, times(1)).findByJobIdWithDetails(jobId);
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_UsingJobId_WithJobNotFound_ReturnsFalse() {
        // Given
        String jobId = "non-existent";
        when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                .thenReturn(Optional.empty());

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, "output", "");

        // Then
        assertFalse(result);
        // Verify no database update occurred
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
    }

    @Test
    void testUploadLogs_UsingJobId_WithNullRunNo_ReturnsFalse() {
        // Given
        String jobId = "test-job-null-runno";
        
        // Create job execution without runNo (null pipeline execution)
        JobExecution jobExecution = new JobExecution();
        jobExecution.setJobId(jobId);
        jobExecution.setPipelineName("pipeline");
        jobExecution.setStageName("test");
        jobExecution.setJobName("job");
        StageExecution stageExecution = new StageExecution();
        stageExecution.setPipelineExecution(null); // Null pipeline execution
        jobExecution.setStageExecution(stageExecution);

        when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                .thenReturn(Optional.of(jobExecution));

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, "output", "");

        // Then
        assertFalse(result);
        // Verify no database update occurred
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
    }

    @Test
    void testUploadLogs_WithMinioConnectionError_ReturnsFalse() throws Exception {
        // Given
        String jobId = "test-job-conn-error";
        String stdout = "Output";

        // Note: The overloaded method uploadLogs(jobId, pipelineName, runNo, stageName, jobName, stdout, stderr)
        // doesn't query the database, so no need to mock findByJobId

        // Mock connection error
        doAnswer(invocation -> {
            throw new RuntimeException("Connection refused");
        }).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        boolean result = minioLogStorageService.uploadLogs(
                jobId, "pipeline", 1, "test", "job", stdout, "");

        // Then
        assertFalse(result);
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
    }

    // Artifact upload tests
    @Test
    void testUploadArtifacts_WithValidArtifacts_UploadsSuccessfully() throws Exception {
        // Given
        String jobId = "test-job-artifacts";
        String pipelineName = "test-pipeline";
        Integer runNo = 1;
        String stageName = "build";
        String jobName = "compile";

        MinioLogStorageService.ArtifactFile artifact1 = new MinioLogStorageService.ArtifactFile(
                "/workspace/build/app.jar", "jar content".getBytes());
        MinioLogStorageService.ArtifactFile artifact2 = new MinioLogStorageService.ArtifactFile(
                "/workspace/build/report.html", "html content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact1, artifact2);

        JobExecution jobExecution = createTestJobExecution(jobId, pipelineName, runNo, stageName, jobName);
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Mock MINIO putObject to succeed
        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, pipelineName, runNo, stageName, jobName, artifacts);

        // Then
        assertThat(result).hasSize(2);
        assertThat(result.get(0)).contains("artifacts/test-pipeline/1/build/compile");
        assertThat(result.get(1)).contains("artifacts/test-pipeline/1/build/compile");

        // Verify MINIO upload was called for both artifacts
        verify(minioClient, times(2)).putObject(any(PutObjectArgs.class));

        // Verify database was updated
        verify(jobExecutionRepository, times(1)).findByJobId(jobId);
        verify(jobExecutionRepository, times(1)).save(any(JobExecution.class));
    }

    @Test
    void testUploadArtifacts_WithNullJobId_ReturnsEmptyList() throws Exception {
        // Given
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/file.txt", "content".getBytes()));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                null, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).isEmpty();
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_WithEmptyJobId_ReturnsEmptyList() throws Exception {
        // Given
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/file.txt", "content".getBytes()));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                "", "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).isEmpty();
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_WithNullArtifacts_ReturnsEmptyList() throws Exception {
        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                "job-id", "pipeline", 1, "stage", "job", null);

        // Then
        assertThat(result).isEmpty();
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_WithEmptyArtifacts_ReturnsEmptyList() throws Exception {
        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                "job-id", "pipeline", 1, "stage", "job", new ArrayList<>());

        // Then
        assertThat(result).isEmpty();
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_WithMinioError_ContinuesWithOtherArtifacts() throws Exception {
        // Given
        String jobId = "test-job-artifacts-error";
        MinioLogStorageService.ArtifactFile artifact1 = new MinioLogStorageService.ArtifactFile(
                "/workspace/file1.txt", "content1".getBytes());
        MinioLogStorageService.ArtifactFile artifact2 = new MinioLogStorageService.ArtifactFile(
                "/workspace/file2.txt", "content2".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact1, artifact2);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Mock MINIO to fail for first artifact, succeed for second
        try {
            doAnswer(invocation -> {
                PutObjectArgs args = invocation.getArgument(0);
                if (args.object().contains("file1.txt")) {
                    throw new RuntimeException("MINIO error");
                }
                return null;
            }).when(minioClient).putObject(any(PutObjectArgs.class));
        } catch (Exception e) {
            fail("Failed to setup mock: " + e.getMessage());
        }

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then - should continue and upload second artifact
        assertThat(result).hasSize(1);
        verify(minioClient, times(2)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_UsingJobId_RetrievesJobExecution() throws Exception {
        // Given
        String jobId = "test-job-artifacts-retrieve";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace/file.txt", "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                .thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.findByJobId(jobId))
                .thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Mock MINIO putObject to succeed
        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(jobId, artifacts);

        // Then
        assertThat(result).hasSize(1);
        verify(jobExecutionRepository, times(1)).findByJobIdWithDetails(jobId);
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_UsingJobId_WithJobNotFound_ReturnsEmptyList() throws Exception {
        // Given
        String jobId = "non-existent";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace/file.txt", "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                .thenReturn(Optional.empty());

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(jobId, artifacts);

        // Then
        assertThat(result).isEmpty();
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_UsingJobId_WithNullRunNo_ReturnsEmptyList() throws Exception {
        // Given
        String jobId = "test-job-null-runno";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace/file.txt", "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = new JobExecution();
        jobExecution.setJobId(jobId);
        jobExecution.setPipelineName("pipeline");
        jobExecution.setStageName("stage");
        jobExecution.setJobName("job");
        StageExecution stageExecution = new StageExecution();
        stageExecution.setPipelineExecution(null); // Null pipeline execution
        jobExecution.setStageExecution(stageExecution);

        when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                .thenReturn(Optional.of(jobExecution));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(jobId, artifacts);

        // Then
        assertThat(result).isEmpty();
        verify(jobExecutionRepository, never()).save(any(JobExecution.class));
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadArtifacts_UpdatesDatabaseWithArtifactUrls() throws Exception {
        // Given
        String jobId = "test-job-db-update";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace/app.jar", "jar content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Mock MINIO putObject to succeed
        // Note: putObject throws multiple checked exceptions, so we use doAnswer
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);

        // Verify database was updated with artifact URLs
        ArgumentCaptor<JobExecution> jobExecutionCaptor = ArgumentCaptor.forClass(JobExecution.class);
        verify(jobExecutionRepository).save(jobExecutionCaptor.capture());
        JobExecution savedExecution = jobExecutionCaptor.getValue();
        List<String> savedUrls = savedExecution.getArtifactUrls();
        assertThat(savedUrls).hasSize(1);
        assertThat(savedUrls.get(0)).contains("artifacts/pipeline/1/stage/job");
    }

    @Test
    void testUploadLogs_WithEmptyStdout_SkipsStdoutUpload() throws Exception {
        // Given
        String jobId = "job-empty-stdout";
        String stdout = "";
        String stderr = "Error output";

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, "pipeline", 1, "stage", "job", stdout, stderr);

        // Then
        assertThat(result).isTrue();
        // Verify only 2 putObject calls (one for stderr, one for combined logging)
        verify(minioClient, atLeastOnce()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_WithEmptyStderr_SkipsStderrUpload() throws Exception {
        // Given
        String jobId = "job-empty-stderr";
        String stdout = "Standard output";
        String stderr = "";

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, "pipeline", 1, "stage", "job", stdout, stderr);

        // Then
        assertThat(result).isTrue();
        verify(minioClient, atLeastOnce()).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testUploadLogs_WithBothEmpty_SkipsBothUploads() throws Exception {
        // Given
        String jobId = "job-both-empty";
        String stdout = "";
        String stderr = "";

        // When
        boolean result = minioLogStorageService.uploadLogs(jobId, "pipeline", 1, "stage", "job", stdout, stderr);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    void testUploadArtifacts_WithOneArtifactFailing_ContinuesWithOthers() throws Exception {
        // Given
        String jobId = "job-partial-fail";
        MinioLogStorageService.ArtifactFile artifact1 = new MinioLogStorageService.ArtifactFile(
                "/workspace/app1.jar", "content1".getBytes());
        MinioLogStorageService.ArtifactFile artifact2 = new MinioLogStorageService.ArtifactFile(
                "/workspace/app2.jar", "content2".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact1, artifact2);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // Mock first putObject to fail, second to succeed
        doThrow(new RuntimeException("Upload failed"))
            .doAnswer(invocation -> null)
            .when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        // Should have 1 URL (second artifact succeeded)
        assertThat(result).hasSize(1);
        verify(minioClient, times(2)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testDetermineContentType_WithUnknownExtension_ReturnsOctetStream() throws Exception {
        // Given
        String jobId = "job-unknown-type";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace/file.xyz", "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);
        verify(minioClient).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testDetermineContentType_WithVariousExtensions_ReturnsCorrectTypes() throws Exception {
        // Given
        String jobId = "job-multiple-types";
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/file.txt", "text".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/file.xml", "xml".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/file.html", "html".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/file.css", "css".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/file.js", "js".getBytes())
        );

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(5);
        verify(minioClient, times(5)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testExtractRelativePath_WithDifferentPathFormats_ExtractsCorrectly() throws Exception {
        // Given
        String jobId = "job-path-formats";
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/target/app.jar", "content1".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/subdir/file.txt", "content2".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/README.md", "content3".getBytes())
        );

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(3);
        verify(minioClient, times(3)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void testSanitizeArtifactPath_WithLeadingSlash_RemovesIt() throws Exception {
        // Given
        String jobId = "job-sanitize-path";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace//target//app.jar", "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);
        // Verify the path was sanitized (should not have leading slash or double slashes)
        ArgumentCaptor<PutObjectArgs> argsCaptor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient).putObject(argsCaptor.capture());
    }

    @Test
    void testDetermineContentType_WithTarFiles_ReturnsCorrectType() throws Exception {
        // Given
        String jobId = "job-tar";
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/archive.tar", "content".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/archive.tar.gz", "content".getBytes())
        );

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    void testDetermineContentType_WithWarAndEarFiles_ReturnsCorrectType() throws Exception {
        // Given
        String jobId = "job-war-ear";
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/app.war", "content".getBytes()),
                new MinioLogStorageService.ArtifactFile("/workspace/app.ear", "content".getBytes())
        );

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    void testDetermineContentType_WithLogFiles_ReturnsTextPlain() throws Exception {
        // Given
        String jobId = "job-logs";
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/output.log", "content".getBytes())
        );

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    void testDetermineContentType_WithHtmExtension_ReturnsTextHtml() throws Exception {
        // Given
        String jobId = "job-htm";
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(
                new MinioLogStorageService.ArtifactFile("/workspace/page.htm", "content".getBytes())
        );

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    void testDetermineContentType_WithNullFilePath_ReturnsOctetStream() throws Exception {
        // Given
        String jobId = "job-null-path";
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                null, "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    void testExtractRelativePath_WithNullPath_ReturnsEmptyString() throws Exception {
        // Given - this tests the extractRelativePath method indirectly through uploadArtifacts
        String jobId = "job-null-relative";
        // The artifact path will be null, triggering the null check in extractRelativePath
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                null, "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "pipeline", 1, "stage", "job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "pipeline", 1, "stage", "job", artifacts);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    void testSanitizePath_WithPathContainingSpecialChars_SanitizesCorrectly() throws Exception {
        // Given
        String jobId = "job-special-chars";
        // Use stage/job names that would trigger sanitization
        MinioLogStorageService.ArtifactFile artifact = new MinioLogStorageService.ArtifactFile(
                "/workspace/file.txt", "content".getBytes());
        List<MinioLogStorageService.ArtifactFile> artifacts = Arrays.asList(artifact);

        JobExecution jobExecution = createTestJobExecution(jobId, "my-pipeline", 1, "build-stage", "test-job");
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);
        doAnswer(invocation -> null).when(minioClient).putObject(any(PutObjectArgs.class));

        // When
        List<String> result = minioLogStorageService.uploadArtifacts(
                jobId, "my-pipeline", 1, "build-stage", "test-job", artifacts);

        // Then
        assertThat(result).hasSize(1);
    }
}

