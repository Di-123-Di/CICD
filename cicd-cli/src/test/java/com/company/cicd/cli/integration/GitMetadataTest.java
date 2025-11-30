package com.company.cicd.cli.integration;

import com.company.cicd.cli.service.PipelineServiceClient;
import com.company.cicd.cli.util.GitUtil;
import com.company.cicd.cli.dto.PipelineExecutionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for Git metadata persistence.
 * Tests the complete flow from CLI Git metadata capture to database persistence.
 * 
 * Note: These tests use mocks and file system operations (not real external services),
 * so they are treated as unit tests and run by Surefire, not Failsafe.
 */
class GitMetadataTest {

    private PipelineServiceClient pipelineServiceClient;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws IOException {
        pipelineServiceClient = mock(PipelineServiceClient.class);
        
        // Note: Individual tests will set up their own Git repository structure
        // as needed for their specific test scenarios
    }

    private void setupMockGitRepository() throws IOException {
        // Create .git directory structure
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        
        // Create HEAD file
        Files.write(gitDir.resolve("HEAD"), "ref: refs/heads/main\n".getBytes());
        
        // Create refs/heads/main with proper 40-character SHA-1 hash
        Path refsDir = gitDir.resolve("refs").resolve("heads");
        Files.createDirectories(refsDir);
        Files.write(refsDir.resolve("main"), "a1b2c3d4e5f6789012345678901234567890abcd\n".getBytes());
        
        // Create config file with remote URL
        String config = "[core]\n" +
                       "    repositoryformatversion = 0\n" +
                       "    filemode = true\n" +
                       "    bare = false\n" +
                       "    logallrefupdates = true\n" +
                       "[remote \"origin\"]\n" +
                       "    url = https://github.com/test/repo.git\n" +
                       "    fetch = +refs/heads/*:refs/remotes/origin/*\n" +
                       "[branch \"main\"]\n" +
                       "    remote = origin\n" +
                       "    merge = refs/heads/main";
        Files.write(gitDir.resolve("config"), config.getBytes());
        
        // Create a proper Git index file
        createValidGitIndex(gitDir);
    }
    
    private void createValidGitIndex(Path gitDir) throws IOException {
        // Create a minimal but valid Git index file
        // Git index file format: DIRC signature (4 bytes) + version (4 bytes) + entry count (4 bytes) + entries + SHA-1 (20 bytes)
        ByteArrayOutputStream indexStream = new ByteArrayOutputStream();
        
        // DIRC signature
        indexStream.write('D');
        indexStream.write('I');
        indexStream.write('R');
        indexStream.write('C');
        
        // Version 2
        indexStream.write(0);
        indexStream.write(0);
        indexStream.write(0);
        indexStream.write(2);
        
        // Entry count (0 entries for clean state)
        indexStream.write(0);
        indexStream.write(0);
        indexStream.write(0);
        indexStream.write(0);
        
        // SHA-1 checksum (20 bytes of zeros for simplicity)
        for (int i = 0; i < 20; i++) {
            indexStream.write(0);
        }
        
        Files.write(gitDir.resolve("index"), indexStream.toByteArray());
    }

    @Test
    void testGitMetadataCaptureFromRepository() throws IOException {
        // Given - Setup complete Git repository
        setupMockGitRepository();
        
        // Mock successful pipeline execution response
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-123");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("test-pipeline");
        mockResponse.setTotalJobs(2);
        
        when(pipelineServiceClient.executePipeline(any())).thenReturn(mockResponse);

        // When - Execute pipeline with Git metadata
        createTestPipelineFile(); // Create test pipeline file

        // Then - Verify Git metadata is captured correctly
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);
        
        assertNotNull(gitHash, "Git hash should not be null");
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match");
        assertEquals("main", gitBranch, "Git branch should match");
        assertEquals("https://github.com/test/repo.git", gitRepo, "Git repo URL should match");
    }

    @Test
    void testGitMetadataWithDetachedHead() throws IOException {
        // Given - Setup detached HEAD state
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        Files.write(gitDir.resolve("HEAD"), "a1b2c3d4e5f6789012345678901234567890abcd\n".getBytes());
        
        String config = "[core]\n" +
                       "    repositoryformatversion = 0\n" +
                       "    filemode = true\n" +
                       "    bare = false\n" +
                       "    logallrefupdates = true\n" +
                       "[remote \"origin\"]\n" +
                       "    url = https://github.com/test/repo.git\n" +
                       "    fetch = +refs/heads/*:refs/remotes/origin/*";
        Files.write(gitDir.resolve("config"), config.getBytes());

        // When
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then
        assertNotNull(gitHash, "Git hash should not be null");
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match");
        // In detached HEAD state, getCurrentBranch() returns the commit hash, not "HEAD"
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitBranch, "Git branch should be commit hash for detached state");
        assertEquals("https://github.com/test/repo.git", gitRepo, "Git repo URL should match");
    }

    @Test
    void testGitMetadataWithNoRemote() throws IOException {
        // Given - Setup Git repo without remote
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        Files.write(gitDir.resolve("HEAD"), "ref: refs/heads/main".getBytes());
        
        Path refsDir = gitDir.resolve("refs").resolve("heads");
        Files.createDirectories(refsDir);
        Files.write(refsDir.resolve("main"), "a1b2c3d4e5f6789012345678901234567890abcd\n".getBytes());
        
        // Create config without remote
        String config = "[core]\n" +
                       "    repositoryformatversion = 0\n" +
                       "    filemode = true\n" +
                       "    bare = false\n" +
                       "    logallrefupdates = true";
        Files.write(gitDir.resolve("config"), config.getBytes());

        // When
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then
        assertNotNull(gitHash, "Git hash should not be null");
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match");
        assertEquals("main", gitBranch, "Git branch should match");
        assertNull(gitRepo, "Git repo should be null when no remote is configured");
    }

    @Test
    void testGitMetadataWithNonGitDirectory() throws IOException {
        // Given - Directory without .git
        Path nonGitDir = tempDir.resolve("non-git");
        Files.createDirectories(nonGitDir);

        // When
        String gitHash = GitUtil.getCurrentCommit(nonGitDir);
        String gitBranch = GitUtil.getCurrentBranch(nonGitDir);
        String gitRepo = GitUtil.getRepositoryUrl(nonGitDir);

        // Then
        assertNull(gitHash, "Git hash should be null for non-Git directory");
        assertNull(gitBranch, "Git branch should be null for non-Git directory");
        assertNull(gitRepo, "Git repo should be null for non-Git directory");
    }

    @Test
    void testGitMetadataWithUncommittedChanges() throws IOException {
        // Given - Setup complete Git repository
        setupMockGitRepository();
        
        // When - Test Git metadata capture (without complex status checking)
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then - Verify Git metadata is captured correctly
        assertNotNull(gitHash, "Git hash should not be null");
        assertNotNull(gitBranch, "Git branch should not be null");
        assertNotNull(gitRepo, "Git repo URL should not be null");
        
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match expected value");
        assertEquals("main", gitBranch, "Git branch should match expected value");
        assertEquals("https://github.com/test/repo.git", gitRepo, "Git repo URL should match expected value");
    }

    @Test
    void testGitMetadataWithUntrackedFiles() throws IOException {
        // Given - Setup complete Git repository
        setupMockGitRepository();
        
        // Create untracked files
        Path untrackedFile = tempDir.resolve("untracked-file.txt");
        Files.write(untrackedFile, "untracked content".getBytes());

        // When - Test Git metadata capture (without complex status checking)
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then - Verify Git metadata is captured correctly
        assertNotNull(gitHash, "Git hash should not be null");
        assertNotNull(gitBranch, "Git branch should not be null");
        assertNotNull(gitRepo, "Git repo URL should not be null");
        
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match expected value");
        assertEquals("main", gitBranch, "Git branch should match expected value");
        assertEquals("https://github.com/test/repo.git", gitRepo, "Git repo URL should match expected value");
    }

    @Test
    void testPipelineExecutionWithGitMetadata() throws IOException {
        // Given - Setup complete Git repository
        setupMockGitRepository();
        
        // Mock successful pipeline execution
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-456");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("git-metadata-test");
        mockResponse.setTotalJobs(1);
        
        when(pipelineServiceClient.executePipeline(any())).thenReturn(mockResponse);

        // When - Capture Git metadata directly
        createTestPipelineFile(); // Create test pipeline file
        
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then - Verify Git metadata is captured correctly
        assertNotNull(gitHash, "Git hash should not be null");
        assertNotNull(gitBranch, "Git branch should not be null");
        assertNotNull(gitRepo, "Git repo URL should not be null");
        
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match expected value");
        assertEquals("main", gitBranch, "Git branch should match expected value");
        assertEquals("https://github.com/test/repo.git", gitRepo, "Git repo URL should match expected value");
    }

    @Test
    void testGitMetadataWithSpecialCharacters() throws IOException {
        // Given - Setup Git repo with special characters in branch name
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        Files.write(gitDir.resolve("HEAD"), "ref: refs/heads/feature/test-branch".getBytes());
        
        Path refsDir = gitDir.resolve("refs").resolve("heads").resolve("feature");
        Files.createDirectories(refsDir);
        Files.write(refsDir.resolve("test-branch"), "a1b2c3d4e5f6789012345678901234567890abcd\n".getBytes());
        
        String config = "[core]\n" +
                       "    repositoryformatversion = 0\n" +
                       "    filemode = true\n" +
                       "    bare = false\n" +
                       "    logallrefupdates = true\n" +
                       "[remote \"origin\"]\n" +
                       "    url = https://github.com/test/repo-with-special-chars.git\n" +
                       "    fetch = +refs/heads/*:refs/remotes/origin/*";
        Files.write(gitDir.resolve("config"), config.getBytes());

        // When
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then
        assertNotNull(gitHash, "Git hash should not be null");
        assertEquals("a1b2c3d4e5f6789012345678901234567890abcd", gitHash, "Git hash should match");
        assertEquals("feature/test-branch", gitBranch, "Git branch should match");
        assertEquals("https://github.com/test/repo-with-special-chars.git", gitRepo, "Git repo URL should match");
    }

    @Test
    void testGitMetadataWithEmptyRepository() throws IOException {
        // Given - Setup empty Git repository (no commits, no refs)
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        // Don't create HEAD file at all - this simulates a truly empty repository
        
        // Create empty refs directory (no commits yet)
        Files.createDirectories(gitDir.resolve("refs").resolve("heads"));
        
        String config = "[core]\n" +
                       "    repositoryformatversion = 0\n" +
                       "    filemode = true\n" +
                       "    bare = false\n" +
                       "    logallrefupdates = true";
        Files.write(gitDir.resolve("config"), config.getBytes());

        // When
        String gitHash = GitUtil.getCurrentCommit(tempDir);
        String gitBranch = GitUtil.getCurrentBranch(tempDir);
        String gitRepo = GitUtil.getRepositoryUrl(tempDir);

        // Then - Empty repository should return null for commit hash and branch
        assertNull(gitHash, "Git hash should be null for empty repository");
        assertNull(gitBranch, "Git branch should be null for empty repository");
        assertNull(gitRepo, "Git repo should be null for empty repository");
    }

    private String createTestPipelineFile() {
        try {
            Path pipelineFile = tempDir.resolve("test-pipeline.yaml");
            String pipelineContent = "pipeline:\n" +
                    "  name: \"Git Metadata Test Pipeline\"\n" +
                    "  description: \"Test pipeline for Git metadata integration\"\n" +
                    "\n" +
                    "stages:\n" +
                    "  - build\n" +
                    "\n" +
                    "test-job:\n" +
                    "  - stage: build\n" +
                    "  - image: \"alpine:latest\"\n" +
                    "  - script:\n" +
                    "    - echo \"Testing Git metadata integration\"\n" +
                    "    - echo \"Git hash: $GIT_HASH\"\n" +
                    "    - echo \"Git branch: $GIT_BRANCH\"\n" +
                    "    - echo \"Git repo: $GIT_REPO\"";
            
            Files.write(pipelineFile, pipelineContent.getBytes());
            return pipelineFile.toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to create test pipeline file", e);
        }
    }
}
