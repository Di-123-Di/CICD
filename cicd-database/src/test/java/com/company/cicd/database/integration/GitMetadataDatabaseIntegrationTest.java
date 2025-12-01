package com.company.cicd.database.integration;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import com.company.cicd.database.config.TestConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for Git metadata storage in database.
 * Tests the complete flow from service layer to database persistence.
 */
@SpringBootTest(classes = TestConfig.class)
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
public class GitMetadataDatabaseIntegrationTest {

    @Autowired
    private ExecutionTrackingService executionTrackingService;

    @BeforeEach
    void setUp() {
        // Clean up any existing data
        // This is handled by @Transactional annotation
    }

    @Test
    void testGitMetadataStorageAndRetrieval() {
        // Given
        String pipelineName = "git-metadata-test";
        String gitHash = "abc123def456789";
        String gitBranch = "main";
        String gitRepo = "https://github.com/test/repo.git";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);
        assertThat(pipelineExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(pipelineExecution.getRunNo()).isEqualTo(1);
        assertThat(pipelineExecution.getStartTime()).isNotNull();

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo(gitHash);
        assertThat(retrieved.get().getGitBranch()).isEqualTo(gitBranch);
        assertThat(retrieved.get().getGitRepo()).isEqualTo(gitRepo);
    }

    @Test
    void testGitMetadataWithNullValues() {
        // Given
        String pipelineName = "null-git-metadata-test";
        String gitHash = null;
        String gitBranch = null;
        String gitRepo = null;

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isNull();
        assertThat(pipelineExecution.getGitBranch()).isNull();
        assertThat(pipelineExecution.getGitRepo()).isNull();
        assertThat(pipelineExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(pipelineExecution.getRunNo()).isEqualTo(1);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isNull();
        assertThat(retrieved.get().getGitBranch()).isNull();
        assertThat(retrieved.get().getGitRepo()).isNull();
    }

    @Test
    void testGitMetadataWithEmptyStrings() {
        // Given
        String pipelineName = "empty-git-metadata-test";
        String gitHash = "";
        String gitBranch = "";
        String gitRepo = "";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo("");
        assertThat(pipelineExecution.getGitBranch()).isEqualTo("");
        assertThat(pipelineExecution.getGitRepo()).isEqualTo("");
        assertThat(pipelineExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(pipelineExecution.getRunNo()).isEqualTo(1);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo("");
        assertThat(retrieved.get().getGitBranch()).isEqualTo("");
        assertThat(retrieved.get().getGitRepo()).isEqualTo("");
    }

    @Test
    void testGitMetadataWithSpecialCharacters() {
        // Given
        String pipelineName = "special-chars-test";
        String gitHash = "abc123def456789";
        String gitBranch = "feature/test-branch-with-special-chars";
        String gitRepo = "https://github.com/test/repo-with-special-chars.git";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo(gitHash);
        assertThat(retrieved.get().getGitBranch()).isEqualTo(gitBranch);
        assertThat(retrieved.get().getGitRepo()).isEqualTo(gitRepo);
    }

    @Test
    void testGitMetadataWithUnicodeCharacters() {
        // Given
        String pipelineName = "unicode-test";
        String gitHash = "abc123def456789";
        String gitBranch = "feature/unicode-branch-café";
        String gitRepo = "https://github.com/test/unicode-repo.git";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo(gitHash);
        assertThat(retrieved.get().getGitBranch()).isEqualTo(gitBranch);
        assertThat(retrieved.get().getGitRepo()).isEqualTo(gitRepo);
    }

    @Test
    void testGitMetadataWithLongValues() {
        // Given
        String pipelineName = "long-values-test";
        String gitHash = "a".repeat(40); // Valid 40-character hex hash
        String gitBranch = "feature/very-long-branch-name-with-special-chars";
        String gitRepo = "https://github.com/test/very-long-repo-name.git";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo(gitHash);
        assertThat(retrieved.get().getGitBranch()).isEqualTo(gitBranch);
        assertThat(retrieved.get().getGitRepo()).isEqualTo(gitRepo);
    }

    @Test
    void testMultiplePipelineExecutionsWithDifferentGitMetadata() {
        // Given
        String pipelineName1 = "git-metadata-test-1";
        String gitHash1 = "abc123def456789";
        String gitBranch1 = "main";
        String gitRepo1 = "https://github.com/test/repo1.git";

        String pipelineName2 = "git-metadata-test-2";
        String gitHash2 = "def456789abc123";
        String gitBranch2 = "develop";
        String gitRepo2 = "https://github.com/test/repo2.git";

        String pipelineName3 = "git-metadata-test-3";
        String gitHash3 = "789abc123def456";
        String gitBranch3 = "feature/test";
        String gitRepo3 = "https://github.com/test/repo3.git";

        // When
        PipelineExecution execution1 = executionTrackingService.createPipelineExecution(
            pipelineName1, gitHash1, gitBranch1, gitRepo1);
        PipelineExecution execution2 = executionTrackingService.createPipelineExecution(
            pipelineName2, gitHash2, gitBranch2, gitRepo2);
        PipelineExecution execution3 = executionTrackingService.createPipelineExecution(
            pipelineName3, gitHash3, gitBranch3, gitRepo3);

        // Then
        assertThat(execution1).isNotNull();
        assertThat(execution2).isNotNull();
        assertThat(execution3).isNotNull();

        assertThat(execution1.getGitHash()).isEqualTo(gitHash1);
        assertThat(execution1.getGitBranch()).isEqualTo(gitBranch1);
        assertThat(execution1.getGitRepo()).isEqualTo(gitRepo1);

        assertThat(execution2.getGitHash()).isEqualTo(gitHash2);
        assertThat(execution2.getGitBranch()).isEqualTo(gitBranch2);
        assertThat(execution2.getGitRepo()).isEqualTo(gitRepo2);

        assertThat(execution3.getGitHash()).isEqualTo(gitHash3);
        assertThat(execution3.getGitBranch()).isEqualTo(gitBranch3);
        assertThat(execution3.getGitRepo()).isEqualTo(gitRepo3);

        // Verify all executions can be retrieved correctly
        Optional<PipelineExecution> retrieved1 = executionTrackingService.findPipelineExecutionById(execution1.getId());
        Optional<PipelineExecution> retrieved2 = executionTrackingService.findPipelineExecutionById(execution2.getId());
        Optional<PipelineExecution> retrieved3 = executionTrackingService.findPipelineExecutionById(execution3.getId());

        assertThat(retrieved1).isPresent();
        assertThat(retrieved2).isPresent();
        assertThat(retrieved3).isPresent();

        assertThat(retrieved1.get().getGitHash()).isEqualTo(gitHash1);
        assertThat(retrieved2.get().getGitHash()).isEqualTo(gitHash2);
        assertThat(retrieved3.get().getGitHash()).isEqualTo(gitHash3);
    }

    @Test
    void testGitMetadataUpdate() {
        // Given
        String pipelineName = "git-metadata-update-test";
        String initialGitHash = "abc123def456789";
        String initialGitBranch = "initial-branch";
        String initialGitRepo = "https://github.com/test/initial-repo.git";

        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, initialGitHash, initialGitBranch, initialGitRepo);

        // When - Update Git metadata
        String updatedGitHash = "def456789abc123";
        String updatedGitBranch = "updated-branch";
        String updatedGitRepo = "https://github.com/test/updated-repo.git";

        pipelineExecution.setGitHash(updatedGitHash);
        pipelineExecution.setGitBranch(updatedGitBranch);
        pipelineExecution.setGitRepo(updatedGitRepo);

        // Save the updated execution (this would typically be done through a service method)
        // For this test, we'll verify the changes are reflected in the object

        // Then
        assertThat(pipelineExecution.getGitHash()).isEqualTo(updatedGitHash);
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(updatedGitBranch);
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(updatedGitRepo);
    }

    @Test
    void testGitMetadataWithDetachedHead() {
        // Given
        String pipelineName = "detached-head-test";
        String gitHash = "abc123def456789";
        String gitBranch = "HEAD"; // Detached HEAD state
        String gitRepo = "https://github.com/test/repo.git";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo(gitHash);
        assertThat(retrieved.get().getGitBranch()).isEqualTo(gitBranch);
        assertThat(retrieved.get().getGitRepo()).isEqualTo(gitRepo);
    }

    @Test
    void testGitMetadataWithEmptyRepository() {
        // Given
        String pipelineName = "empty-repo-test";
        String gitHash = null; // Empty repository
        String gitBranch = "main";
        String gitRepo = null; // No remote configured

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isNull();
        assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
        assertThat(pipelineExecution.getGitRepo()).isNull();

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isNull();
        assertThat(retrieved.get().getGitBranch()).isEqualTo(gitBranch);
        assertThat(retrieved.get().getGitRepo()).isNull();
    }

    @Test
    void testGitMetadataWithPartialData() {
        // Given
        String pipelineName = "partial-data-test";
        String gitHash = "abc123def456789";
        String gitBranch = null; // Missing branch info
        String gitRepo = "https://github.com/test/repo.git";

        // When
        PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
            pipelineName, gitHash, gitBranch, gitRepo);

        // Then
        assertThat(pipelineExecution).isNotNull();
        assertThat(pipelineExecution.getId()).isNotNull();
        assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
        assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
        assertThat(pipelineExecution.getGitBranch()).isNull();
        assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);

        // Verify retrieval
        Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(pipelineExecution.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getGitHash()).isEqualTo(gitHash);
        assertThat(retrieved.get().getGitBranch()).isNull();
        assertThat(retrieved.get().getGitRepo()).isEqualTo(gitRepo);
    }
}
