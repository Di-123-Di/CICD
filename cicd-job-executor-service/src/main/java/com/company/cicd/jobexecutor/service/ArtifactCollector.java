package com.company.cicd.jobexecutor.service;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CopyArchiveFromContainerCmd;
import com.github.dockerjava.api.command.ExecCreateCmdResponse;
import com.github.dockerjava.api.model.Frame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Service for collecting artifacts from Docker containers based on pattern specifications.
 * Supports single files, directories, and pattern matching with * and **.
 */
@Service
public class ArtifactCollector {

    private static final Logger logger = LoggerFactory.getLogger(ArtifactCollector.class);

    /**
     * Collects artifacts from a Docker container based on pattern specifications.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param workingDirectory the working directory in the container
     * @param artifactPatterns the list of artifact patterns to collect
     * @return list of artifact files that were collected
     */
    public List<MinioLogStorageService.ArtifactFile> collectArtifacts(DockerClient dockerClient, String containerId, 
                                                String workingDirectory, List<String> artifactPatterns) {
        if (artifactPatterns == null || artifactPatterns.isEmpty()) {
            logger.debug("No artifact patterns specified for container {}", containerId);
            return new ArrayList<>();
        }

        List<MinioLogStorageService.ArtifactFile> collectedArtifacts = new ArrayList<>();
        Set<String> collectedPaths = new HashSet<>(); // To avoid duplicates

        for (String pattern : artifactPatterns) {
            if (pattern == null || pattern.trim().isEmpty()) {
                logger.warn("Skipping empty artifact pattern");
                continue;
            }

            try {
                List<String> matchingPaths = resolvePattern(dockerClient, containerId, workingDirectory, pattern.trim());
                
                for (String matchingPath : matchingPaths) {
                    if (!collectedPaths.contains(matchingPath)) {
                        collectedPaths.add(matchingPath);
                        
                        // Copy file from container
                        byte[] fileContent = copyFileFromContainer(dockerClient, containerId, matchingPath);
                        if (fileContent != null) {
                            collectedArtifacts.add(new MinioLogStorageService.ArtifactFile(matchingPath, fileContent));
                            logger.debug("Collected artifact: {} from container {}", matchingPath, containerId);
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("Failed to collect artifacts for pattern {}: {}", pattern, e.getMessage());
                // Continue with other patterns even if one fails
            }
        }

        logger.info("Collected {} artifacts from container {}", collectedArtifacts.size(), containerId);
        return collectedArtifacts;
    }

    /**
     * Resolves an artifact pattern to actual file paths in the container.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param workingDirectory the working directory
     * @param pattern the artifact pattern
     * @return list of matching file paths
     */
    private List<String> resolvePattern(DockerClient dockerClient, String containerId, String workingDirectory, String pattern) {
        List<String> matchingPaths = new ArrayList<>();
        
        // Normalize working directory (ensure it ends with /)
        String basePath = workingDirectory;
        if (basePath == null || basePath.isEmpty()) {
            basePath = "/workspace";
        }
        if (!basePath.endsWith("/")) {
            basePath += "/";
        }

        // Resolve pattern relative to working directory
        String fullPattern = basePath + pattern;
        
        // Handle different pattern types
        if (pattern.endsWith("/")) {
            // Directory pattern - collect all files recursively
            matchingPaths.addAll(collectDirectoryFiles(dockerClient, containerId, fullPattern.substring(0, fullPattern.length() - 1)));
        } else if (pattern.contains("**")) {
            // Double star pattern - recursive directory matching
            matchingPaths.addAll(collectRecursivePattern(dockerClient, containerId, basePath, pattern));
        } else if (pattern.contains("*")) {
            // Single star pattern - single level matching
            matchingPaths.addAll(collectSingleStarPattern(dockerClient, containerId, basePath, pattern));
        } else {
            // Single file pattern
            String filePath = fullPattern;
            if (fileExists(dockerClient, containerId, filePath)) {
                matchingPaths.add(filePath);
            } else {
                logger.debug("File does not exist: {}", filePath);
            }
        }

        return matchingPaths;
    }

    /**
     * Collects all files from a directory recursively.
     */
    private List<String> collectDirectoryFiles(DockerClient dockerClient, String containerId, String dirPath) {
        List<String> files = new ArrayList<>();
        try {
            // Use find command to list all files in directory
            String findCommand = String.format("find %s -type f 2>/dev/null || true", dirPath);
            List<String> foundFiles = executeCommandInContainer(dockerClient, containerId, findCommand);
            files.addAll(foundFiles);
        } catch (Exception e) {
            logger.warn("Failed to collect directory files from {}: {}", dirPath, e.getMessage());
        }
        return files;
    }

    /**
     * Collects files matching a recursive pattern (with **).
     */
    private List<String> collectRecursivePattern(DockerClient dockerClient, String containerId, String basePath, String pattern) {
        List<String> files = new ArrayList<>();
        
        try {
            // Convert pattern to find command
            // Example: build/**/doc/ -> find basePath/build -path "*/doc/*" -type f
            String patternPath = basePath + pattern;
            
            // Replace ** with * for find command
            String findPattern = patternPath.replace("**", "*");
            
            // Extract directory part and file pattern
            int lastSlash = findPattern.lastIndexOf('/');
            if (lastSlash > 0) {
                String searchDir = findPattern.substring(0, lastSlash);
                String filePattern = findPattern.substring(lastSlash + 1);
                
                // Use find with -name pattern matching
                String findCommand = String.format("find %s -name '%s' -type f 2>/dev/null || true", 
                    searchDir, filePattern);
                List<String> foundFiles = executeCommandInContainer(dockerClient, containerId, findCommand);
                files.addAll(foundFiles);
            }
        } catch (Exception e) {
            logger.warn("Failed to collect recursive pattern {}: {}", pattern, e.getMessage());
        }
        
        return files;
    }

    /**
     * Collects files matching a single star pattern.
     */
    private List<String> collectSingleStarPattern(DockerClient dockerClient, String containerId, String basePath, String pattern) {
        List<String> files = new ArrayList<>();
        
        try {
            // Convert pattern to find command
            // Example: build/*/doc/ -> find basePath/build -maxdepth 2 -path "*/doc/*" -type f
            String patternPath = basePath + pattern;
            
            // Extract directory part and file pattern
            int lastSlash = patternPath.lastIndexOf('/');
            if (lastSlash > 0) {
                String searchDir = patternPath.substring(0, lastSlash);
                String filePattern = patternPath.substring(lastSlash + 1);
                
                // Count depth by counting slashes in pattern
                int depth = countOccurrences(pattern, '/') + 1;
                
                // Use find with maxdepth and -name pattern matching
                String findCommand = String.format("find %s -maxdepth %d -name '%s' -type f 2>/dev/null || true", 
                    searchDir, depth, filePattern);
                List<String> foundFiles = executeCommandInContainer(dockerClient, containerId, findCommand);
                files.addAll(foundFiles);
            }
        } catch (Exception e) {
            logger.warn("Failed to collect single star pattern {}: {}", pattern, e.getMessage());
        }
        
        return files;
    }
    
    /**
     * Counts occurrences of a character in a string.
     */
    private int countOccurrences(String str, char ch) {
        int count = 0;
        for (int i = 0; i < str.length(); i++) {
            if (str.charAt(i) == ch) {
                count++;
            }
        }
        return count;
    }

    /**
     * Checks if a file exists in the container.
     */
    private boolean fileExists(DockerClient dockerClient, String containerId, String filePath) {
        try {
            String testCommand = String.format("test -f %s || test -d %s", filePath, filePath);
            executeCommandInContainer(dockerClient, containerId, testCommand);
            // If command succeeds (no error), file exists
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * Executes a command in the container and returns the output lines.
     */
    private List<String> executeCommandInContainer(DockerClient dockerClient, String containerId, String command) {
        List<String> outputLines = new ArrayList<>();
        try {
            ExecCreateCmdResponse execCreateCmdResponse = dockerClient.execCreateCmd(containerId)
                    .withCmd("sh", "-c", command)
                    .withAttachStdout(true)
                    .withAttachStderr(true)
                    .exec();

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            dockerClient.execStartCmd(execCreateCmdResponse.getId())
                    .exec(new com.github.dockerjava.api.async.ResultCallback.Adapter<Frame>() {
                        @Override
                        public void onNext(Frame item) {
                            try {
                                outputStream.write(item.getPayload());
                            } catch (Exception e) {
                                logger.warn("Error reading exec output: {}", e.getMessage());
                            }
                        }
                    }).awaitCompletion();

            String output = outputStream.toString(StandardCharsets.UTF_8);
            if (output != null && !output.trim().isEmpty()) {
                String[] lines = output.split("\n");
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty()) {
                        outputLines.add(trimmed);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to execute command in container {}: {}", containerId, e.getMessage());
        }
        return outputLines;
    }

    /**
     * Copies a file from the container.
     */
    private byte[] copyFileFromContainer(DockerClient dockerClient, String containerId, String containerPath) {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            
            CopyArchiveFromContainerCmd copyCmd = dockerClient.copyArchiveFromContainerCmd(containerId, containerPath);
            copyCmd.exec().transferTo(outputStream);
            
            byte[] content = outputStream.toByteArray();
            logger.debug("Copied file {} from container {}, size: {} bytes", containerPath, containerId, content.length);
            return content;
        } catch (Exception e) {
            logger.warn("Failed to copy file {} from container {}: {}", containerPath, containerId, e.getMessage());
            return null;
        }
    }

}

