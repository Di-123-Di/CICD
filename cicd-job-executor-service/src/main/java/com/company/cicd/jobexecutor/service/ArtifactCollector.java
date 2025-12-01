package com.company.cicd.jobexecutor.service;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CopyArchiveFromContainerCmd;
import com.github.dockerjava.api.command.ExecCreateCmdResponse;
import com.github.dockerjava.api.model.Frame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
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
    
    // Constants for artifact collection
    private static final int MAX_RETRIES = 3;
    private static final int RETRY_DELAY_MS = 1000;
    private static final int CONTAINER_START_DELAY_MS = 2000;
    private static final int TAR_BUFFER_SIZE = 8192;
    private static final int WILDCARD_PREFIX_LENGTH = 3; // Length of "**/"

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
                        if (fileContent.length > 0) {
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

        // First, diagnose what's in the container to understand the issue
        logger.debug("Diagnosing container {} file system for pattern: {}", containerId, pattern);
        List<String> workspaceListing = executeCommandInContainer(dockerClient, containerId, "ls -la " + basePath + " 2>/dev/null || echo 'directory not accessible'");
        String workspaceListingInfo;
        if (workspaceListing.isEmpty()) {
            workspaceListingInfo = "empty";
        } else {
            workspaceListingInfo = workspaceListing.get(0);
        }
        logger.info("Container {} workspace listing ({} lines): {}", containerId, workspaceListing.size(), workspaceListingInfo);
        
        // Try to resolve from base path first
        List<String> pathsFromBase = resolvePatternFromPath(dockerClient, containerId, basePath, pattern);
        matchingPaths.addAll(pathsFromBase);
        
        // If no matches found, try common subdirectories where scripts often execute
        // This handles cases where scripts do "cd /workspace/source" before generating artifacts
        if (matchingPaths.isEmpty()) {
            String[] commonSubdirs = {"source", "repo", "project", "build"};
            for (String subdir : commonSubdirs) {
                String altBasePath = basePath + subdir + "/";
                logger.info("No artifacts found in {}, trying alternative path: {}", basePath, altBasePath);
                
                // Check if the subdirectory exists
                List<String> subdirCheck = executeCommandInContainer(dockerClient, containerId, 
                        "test -d " + altBasePath + " && echo 'exists' || echo 'not found'");
                String subdirCheckResult;
                if (subdirCheck.isEmpty()) {
                    subdirCheckResult = "no response";
                } else {
                    subdirCheckResult = subdirCheck.get(0);
                }
                logger.debug("Subdirectory {} check result: {}", altBasePath, subdirCheckResult);
                
                List<String> pathsFromAlt = resolvePatternFromPath(dockerClient, containerId, altBasePath, pattern);
                if (!pathsFromAlt.isEmpty()) {
                    logger.info("Found {} artifacts in alternative path: {}", pathsFromAlt.size(), altBasePath);
                    matchingPaths.addAll(pathsFromAlt);
                    break; // Stop after first successful subdirectory
                }
            }
        }

        return matchingPaths;
    }

    /**
     * Resolves an artifact pattern from a specific base path.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param basePath the base path to search from
     * @param pattern the artifact pattern
     * @return list of matching file paths
     */
    private List<String> resolvePatternFromPath(DockerClient dockerClient, String containerId, String basePath, String pattern) {
        List<String> matchingPaths = new ArrayList<>();
        
        // Resolve pattern relative to base path
        String fullPattern = basePath + pattern;
        
        // Handle different pattern types
        // Check for ** first (before checking for trailing /) since patterns like **/target/classes/ 
        // should use recursive pattern matching, not simple directory collection
        if (pattern.contains("**")) {
            // Double star pattern - recursive directory matching
            // Handle both file and directory patterns with **
            if (pattern.endsWith("/")) {
                // For directory patterns like **/target/classes/, find all matching directories and collect files
                // Remove trailing / and use path-based matching
                String dirPattern = pattern.substring(0, pattern.length() - 1);
                matchingPaths.addAll(collectRecursiveDirectoryPattern(dockerClient, containerId, basePath, dirPattern));
            } else {
                // For file patterns like **/*.jar, use name-based matching
                matchingPaths.addAll(collectRecursivePattern(dockerClient, containerId, basePath, pattern));
            }
        } else if (pattern.endsWith("/")) {
            // Directory pattern - collect all files recursively (no **)
            // Check if pattern contains wildcards (e.g., build/*/doc/)
            String dirPattern = pattern.substring(0, pattern.length() - 1);
            if (dirPattern.contains("*")) {
                // Pattern like build/*/doc/ - need to find matching directories first
                matchingPaths.addAll(collectSingleStarDirectoryPattern(dockerClient, containerId, basePath, dirPattern));
            } else {
                // Simple directory pattern without wildcards
                matchingPaths.addAll(collectDirectoryFiles(dockerClient, containerId, fullPattern.substring(0, fullPattern.length() - 1)));
            }
        } else if (pattern.contains("*")) {
            // Single star pattern - single level matching
            matchingPaths.addAll(collectSingleStarPattern(dockerClient, containerId, basePath, pattern));
        } else {
            // Single file pattern
            String filePath = fullPattern;
            logger.debug("Checking if file exists: {}", filePath);
            if (fileExists(dockerClient, containerId, filePath)) {
                logger.debug("File exists, adding to matching paths: {}", filePath);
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
     * Collects files matching a recursive pattern with double star wildcard.
     * Finds all matching files recursively based on the pattern.
     */
    private List<String> collectRecursivePattern(DockerClient dockerClient, String containerId, String basePath, String pattern) {
        List<String> files = new ArrayList<>();
        
        try {
            // Remove basePath from pattern if it's already included
            String relativePattern = pattern;
            if (pattern.startsWith(basePath)) {
                relativePattern = pattern.substring(basePath.length());
            }
            
            // Handle patterns like **/target/*.jar or **/*.jar
            // Strategy: Split the pattern into directory part and filename part
            // For **/target/*.jar: directory = target, filename = *.jar
            // For **/*.jar: directory = any, filename = *.jar
            
            String filenamePattern = null;
            String directoryPattern = null;
            
            // Find the last / before the filename pattern
            int lastSlash = relativePattern.lastIndexOf('/');
            if (lastSlash >= 0) {
                // Pattern has directory component
                String beforeLastSlash = relativePattern.substring(0, lastSlash);
                filenamePattern = relativePattern.substring(lastSlash + 1);
                
                // Remove ** from directory pattern if it starts with **/
                if (beforeLastSlash.startsWith("**/")) {
                    directoryPattern = beforeLastSlash.substring(WILDCARD_PREFIX_LENGTH); // Remove "**/"
                } else if (beforeLastSlash.equals("**")) {
                    directoryPattern = null; // Match any directory
                } else {
                    directoryPattern = beforeLastSlash.replace("**/", "").replace("/**", "");
                }
            } else {
                // Pattern is just a filename like *.jar (shouldn't happen with **, but handle it)
                filenamePattern = relativePattern.replace("**/", "");
            }
            
            // Build find command
            // If directoryPattern is specified, find directories first, then files in them
            // Otherwise, find files matching filename pattern recursively
            if (directoryPattern != null && !directoryPattern.isEmpty()) {
                // Pattern like **/target/*.jar or **/target/classes/*.class
                // Handle both single-level and multi-level directory patterns
                String findDirsCommand;
                if (directoryPattern.contains("/")) {
                    // Multi-level path like "target/classes" - use path matching
                    findDirsCommand = String.format("find %s -type d -path '*/%s' 2>/dev/null || true", 
                        basePath, directoryPattern);
                } else {
                    // Single directory name like "target" - use name matching
                    findDirsCommand = String.format("find %s -type d -name '%s' 2>/dev/null || true", 
                        basePath, directoryPattern);
                }
                logger.info("Finding directories matching pattern: {}", findDirsCommand);
                List<String> matchingDirs = executeCommandInContainer(dockerClient, containerId, findDirsCommand);
                logger.info("Found {} directories matching pattern '{}'", matchingDirs.size(), directoryPattern);
                
                // If no directories found, try alternative approaches
                if (matchingDirs.isEmpty()) {
                    // Try using grep instead of -name for better compatibility
                    String altFindCommand = String.format("find %s -type d 2>/dev/null | grep -E '/target$' || true", basePath);
                    logger.info("Trying alternative find command: {}", altFindCommand);
                    List<String> altDirs = executeCommandInContainer(dockerClient, containerId, altFindCommand);
                    logger.info("Alternative find found {} directories", altDirs.size());
                    if (!altDirs.isEmpty()) {
                        matchingDirs = altDirs;
                    } else {
                        // Last resort: try to find files directly with the full pattern
                        // This handles cases where directories exist but find -name doesn't work
                        String directFindCommand = String.format("find %s -type f -path '*/target/%s' 2>/dev/null || true", 
                            basePath, filenamePattern);
                        logger.info("Trying direct file search: {}", directFindCommand);
                        List<String> directFiles = executeCommandInContainer(dockerClient, containerId, directFindCommand);
                        logger.info("Direct file search found {} files", directFiles.size());
                        if (!directFiles.isEmpty()) {
                            files.addAll(directFiles);
                            logger.info("Using direct file search results, skipping directory-based search");
                            return files;
                        }
                    }
                }
                
                // For each matching directory, find files matching filename pattern
                // If filenamePattern contains wildcards, search for files; otherwise check if it's a directory
                for (String dir : matchingDirs) {
                    if (dir == null || dir.trim().isEmpty()) {
                        continue; // Skip empty directories
                    }
                    
                    if (filenamePattern.contains("*")) {
                        // Pattern like *.jar - find files matching the pattern
                        String findFilesCommand = String.format("find %s -maxdepth 1 -name '%s' -type f 2>/dev/null || true", 
                            dir, filenamePattern);
                        logger.debug("Finding files in directory {}: {}", dir, findFilesCommand);
                        List<String> dirFiles = executeCommandInContainer(dockerClient, containerId, findFilesCommand);
                        files.addAll(dirFiles);
                    } else {
                        // Pattern like distribution (no wildcard) - could be a file or directory
                        // Check if it's a directory first, if so collect all files in it
                        processNonWildcardPattern(dockerClient, containerId, dir, filenamePattern, files);
                    }
                }
            } else {
                // Pattern like **/*.jar - find all files matching filename pattern recursively
                String findCommand = String.format("find %s -name '%s' -type f 2>/dev/null || true", 
                    basePath, filenamePattern);
                logger.info("Executing recursive pattern find command: {}", findCommand);
                List<String> foundFiles = executeCommandInContainer(dockerClient, containerId, findCommand);
                files.addAll(foundFiles);
            }
            
            logger.info("Found {} files matching recursive pattern {}", files.size(), pattern);
        } catch (RuntimeException e) {
            logger.warn("Failed to collect recursive pattern {}: {}", pattern, e.getMessage(), e);
        }
        
        return files;
    }

    /**
     * Collects files from directories matching a recursive pattern (with ** and ending with /).
     * For patterns like target/classes/, finds all matching directories and collects all files in them.
     */
    private List<String> collectRecursiveDirectoryPattern(DockerClient dockerClient, String containerId, String basePath, String pattern) {
        List<String> files = new ArrayList<>();
        
        try {
            // Pattern like **/target/classes (without trailing /)
            // Split pattern by ** to get the directory name to search for
            String[] parts = pattern.split("\\*\\*/");
            if (parts.length > 0) {
                String targetDir = parts[parts.length - 1]; // e.g., "target/classes"
                
                // Find all directories matching the pattern starting from basePath
                // Use -name for the last component and -path for the full path to handle nested directories
                // Example: find /workspace -type d -path "*/target/classes" -o -name "classes" -path "*/target/*"
                // Better approach: find all directories named "classes" that are inside "target" directories
                String findDirCommand;
                if (targetDir.contains("/")) {
                    // Multi-level path like "target/classes" - use path matching
                    findDirCommand = String.format("find %s -type d -path '*/%s' 2>/dev/null || true", 
                        basePath, targetDir);
                } else {
                    // Single directory name - use name matching
                    findDirCommand = String.format("find %s -type d -name '%s' 2>/dev/null || true", 
                        basePath, targetDir);
                }
                
                logger.debug("Executing find command for recursive directory pattern: {}", findDirCommand);
                List<String> matchingDirs = executeCommandInContainer(dockerClient, containerId, findDirCommand);
                logger.debug("Found {} matching directories for pattern {}", matchingDirs.size(), pattern);
                
                // For each matching directory, collect all files
                for (String dir : matchingDirs) {
                    if (dir != null && !dir.trim().isEmpty()) {
                        logger.debug("Collecting files from directory: {}", dir);
                        List<String> dirFiles = collectDirectoryFiles(dockerClient, containerId, dir);
                        logger.debug("Collected {} files from directory: {}", dirFiles.size(), dir);
                        files.addAll(dirFiles);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to collect recursive directory pattern {}: {}", pattern, e.getMessage(), e);
        }
        
        return files;
    }

    /**
     * Collects files from directories matching a single star pattern.
     * Finds all directories matching the pattern and collects all files in them.
     */
    private List<String> collectSingleStarDirectoryPattern(DockerClient dockerClient, String containerId, String basePath, String pattern) {
        List<String> files = new ArrayList<>();
        
        try {
            // Pattern like build/*/doc (without trailing /)
            // Split pattern by / to find the directory name to search for
            String[] parts = pattern.split("/");
            if (parts.length < 2) {
                logger.warn("Invalid single star directory pattern: {}", pattern);
                return files;
            }
            
            // Find the part before the last / (e.g., "build" for "build/*/doc")
            // and the last part (e.g., "doc")
            StringBuilder searchBaseBuilder = new StringBuilder();
            String targetDir = "";
            int wildcardIndex = -1;
            
            for (int i = 0; i < parts.length; i++) {
                if (parts[i].equals("*")) {
                    wildcardIndex = i;
                    break;
                }
                if (i > 0) {
                    searchBaseBuilder.append("/");
                }
                searchBaseBuilder.append(parts[i]);
            }
            String searchBase = searchBaseBuilder.toString();
            
            if (wildcardIndex >= 0 && wildcardIndex < parts.length - 1) {
                targetDir = parts[parts.length - 1];
            } else {
                logger.warn("Invalid single star directory pattern: {}", pattern);
                return files;
            }
            
            // Find all directories named targetDir that are one level deep from searchBase
            String searchPath = basePath + searchBase;
            int depth = parts.length - wildcardIndex; // Depth from searchBase to targetDir
            String findDirsCommand = String.format("find %s -maxdepth %d -type d -name '%s' 2>/dev/null || true", 
                searchPath, depth, targetDir);
            logger.debug("Finding directories matching pattern: {}", findDirsCommand);
            List<String> matchingDirs = executeCommandInContainer(dockerClient, containerId, findDirsCommand);
            
            // For each matching directory, collect all files
            for (String dir : matchingDirs) {
                if (dir != null && !dir.trim().isEmpty()) {
                    logger.debug("Collecting files from directory: {}", dir);
                    List<String> dirFiles = collectDirectoryFiles(dockerClient, containerId, dir);
                    logger.debug("Collected {} files from directory: {}", dirFiles.size(), dir);
                    files.addAll(dirFiles);
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to collect single star directory pattern {}: {}", pattern, e.getMessage());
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
            // Example: READ* -> find basePath -maxdepth 1 -name 'READ*' -type f
            // Example: *.java -> find basePath -maxdepth 1 -name '*.java' -type f
            String patternPath = basePath + pattern;
            
            // Extract directory part and file pattern
            int lastSlash = patternPath.lastIndexOf('/');
            String searchDir;
            String filePattern;
            
            if (lastSlash > 0) {
                searchDir = patternPath.substring(0, lastSlash);
                filePattern = patternPath.substring(lastSlash + 1);
                
                // Count depth by counting slashes in pattern
                int depth = countOccurrences(pattern, '/') + 1;
                
                // Use find with maxdepth and -name pattern matching
                String findCommand = String.format("find %s -maxdepth %d -name '%s' -type f 2>/dev/null || true", 
                    searchDir, depth, filePattern);
                List<String> foundFiles = executeCommandInContainer(dockerClient, containerId, findCommand);
                files.addAll(foundFiles);
            } else {
                // Pattern has no path, search in basePath
                filePattern = pattern;
                String findCommand = String.format("find %s -maxdepth 1 -name '%s' -type f 2>/dev/null || true", 
                    basePath, filePattern);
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
        } catch (RuntimeException e) {
            return false;
        }
    }
    
    /**
     * Executes a command in the container and returns the output lines.
     * If container is not running, attempts to start it temporarily.
     */
    private List<String> executeCommandInContainer(DockerClient dockerClient, String containerId, String command) {
        List<String> outputLines = new ArrayList<>();
        boolean containerWasStopped = false;
        try {
            // Check container status
            com.github.dockerjava.api.command.InspectContainerResponse containerInfo = 
                    dockerClient.inspectContainerCmd(containerId).exec();
            String status = containerInfo.getState().getStatus();
            
            // If container is not running, start it temporarily
            if (!"running".equals(status)) {
                logger.info("Container {} is not running (status: {}), starting it temporarily for artifact collection", 
                        containerId, status);
                try {
                    dockerClient.startContainerCmd(containerId).exec();
                    containerWasStopped = true;
                    logger.info("Successfully started container {} for artifact collection", containerId);
                    // Wait longer for container to fully start and Docker daemon to be ready
                    // In Kubernetes with dind, this may take a moment
                    Thread.sleep(CONTAINER_START_DELAY_MS);
                    
                    // Verify filesystem is accessible by checking if workspace exists
                    String testCommand = "test -d /workspace && echo 'workspace-exists' || echo 'workspace-missing'";
                    List<String> testResult = executeCommandInContainer(dockerClient, containerId, testCommand);
                    if (!testResult.isEmpty() && testResult.get(0).contains("workspace-missing")) {
                        logger.warn("Container {} workspace directory not found after restart - filesystem may have been cleaned", containerId);
                    } else {
                        logger.debug("Container {} workspace directory verified", containerId);
                    }
                    
                    // Verify container is actually running
                    com.github.dockerjava.api.command.InspectContainerResponse verifyInfo = 
                            dockerClient.inspectContainerCmd(containerId).exec();
                    String verifyStatus = verifyInfo.getState().getStatus();
                    if (!"running".equals(verifyStatus)) {
                        logger.warn("Container {} status after start is {}, not running. Cannot execute command.", 
                                containerId, verifyStatus);
                        return outputLines;
                    }
                } catch (Exception e) {
                    logger.warn("Failed to start container {} for artifact collection: {}", containerId, e.getMessage(), e);
                    return outputLines; // Return empty list if we can't start container
                }
            }
            
            // Retry exec creation in case of connection issues
            ExecCreateCmdResponse execCreateCmdResponse = null;
            for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
                try {
                    execCreateCmdResponse = dockerClient.execCreateCmd(containerId)
                            .withCmd("sh", "-c", command)
                            .withAttachStdout(true)
                            .withAttachStderr(true)
                            .exec();
                    break; // Success, exit retry loop
                } catch (Exception e) {
                    if (attempt < MAX_RETRIES) {
                        logger.warn("Failed to create exec command (attempt {}/{}), retrying: {}", 
                                attempt, MAX_RETRIES, e.getMessage());
                        Thread.sleep((long) RETRY_DELAY_MS * attempt); // Exponential backoff
                    } else {
                        throw e; // Re-throw on final attempt
                    }
                }
            }
            
            if (execCreateCmdResponse == null) {
                logger.error("Failed to create exec command after {} attempts", MAX_RETRIES);
                return outputLines;
            }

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
            logger.debug("Command '{}' output in container {}: {}", command, containerId, output);
            if (output != null && !output.trim().isEmpty()) {
                String[] lines = output.split("\n");
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty()) {
                        outputLines.add(trimmed);
                    }
                }
                logger.info("Command '{}' returned {} lines in container {}", command, outputLines.size(), containerId);
            } else {
                logger.info("Command '{}' returned no output in container {}", command, containerId);
            }
        } catch (Exception e) {
            logger.warn("Failed to execute command '{}' in container {}: {}", command, containerId, e.getMessage(), e);
        } finally {
            // Stop container if we started it
            if (containerWasStopped) {
                try {
                    dockerClient.stopContainerCmd(containerId).exec();
                    logger.info("Stopped container {} after artifact collection", containerId);
                } catch (Exception e) {
                    logger.warn("Failed to stop container {} after artifact collection: {}", containerId, e.getMessage());
                }
            }
        }
        return outputLines;
    }

    /**
     * Copies a file from the container and extracts it from tar format.
     * Docker API returns files in tar format, so we need to extract the actual content.
     */
    private byte[] copyFileFromContainer(DockerClient dockerClient, String containerId, String containerPath) {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            
            CopyArchiveFromContainerCmd copyCmd = dockerClient.copyArchiveFromContainerCmd(containerId, containerPath);
            copyCmd.exec().transferTo(outputStream);
            
            byte[] tarContent = outputStream.toByteArray();
            logger.info("Downloaded tar archive for {} from container {}, size: {} bytes", 
                    containerPath, containerId, tarContent.length);
            
            // Extract file content from tar archive
            byte[] fileContent = extractFileFromTar(tarContent, containerPath);
            if (fileContent.length > 0) {
                logger.info("Successfully extracted file {} from tar, actual size: {} bytes", containerPath, fileContent.length);
                return fileContent;
            } else {
                logger.warn("Could not extract file {} from tar archive", containerPath);
                return new byte[0];
            }
        } catch (Exception e) {
            logger.warn("Failed to copy file {} from container {}: {}", containerPath, containerId, e.getMessage());
            return new byte[0];
        }
    }

    /**
     * Extracts a single file from a tar archive.
     * Docker's copyArchiveFromContainer returns tar format, so we need to extract the actual file.
     */
    private byte[] extractFileFromTar(byte[] tarContent, String expectedPath) {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(tarContent);
             org.apache.commons.compress.archivers.tar.TarArchiveInputStream tarInput = 
                     new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(bais)) {
            
            org.apache.commons.compress.archivers.tar.TarArchiveEntry entry;
            while ((entry = (org.apache.commons.compress.archivers.tar.TarArchiveEntry) tarInput.getNextEntry()) != null) {
                if (entry.isFile()) {
                    // Read file content
                    ByteArrayOutputStream fileOutput = new ByteArrayOutputStream();
                    byte[] buffer = new byte[TAR_BUFFER_SIZE];
                    int bytesRead;
                    while ((bytesRead = tarInput.read(buffer)) != -1) {
                        fileOutput.write(buffer, 0, bytesRead);
                    }
                    
                    logger.info("Extracted file from tar entry: {} (size: {} bytes)", entry.getName(), fileOutput.size());
                    return fileOutput.toByteArray();
                }
            }
            
            logger.warn("No file entry found in tar archive for path: {}", expectedPath);
            return new byte[0];
        } catch (java.io.IOException e) {
            logger.error("Failed to extract file from tar archive for {}: {}", expectedPath, e.getMessage(), e);
            return new byte[0];
        }
    }

    /**
     * Processes a non-wildcard pattern to determine if it's a file or directory.
     * This method is extracted to reduce nesting depth.
     */
    private void processNonWildcardPattern(DockerClient dockerClient, String containerId, 
            String dir, String filenamePattern, List<String> files) {
        // Pattern like distribution (no wildcard) - could be a file or directory
        // Check if it's a directory first, if so collect all files in it
        String targetPath = dir + "/" + filenamePattern;
        // Check if it's a directory
        String testDirCommand = String.format("test -d %s && echo 'dir' || (test -f %s && echo 'file' || echo 'none')", 
            targetPath, targetPath);
        List<String> testResult = executeCommandInContainer(dockerClient, containerId, testDirCommand);
        if (testResult.isEmpty()) {
            return; // No result, skip
        }
        
        String result = testResult.get(0).trim();
        if ("dir".equals(result)) {
            // It's a directory, collect all files
            logger.debug("Target is a directory, collecting all files from: {}", targetPath);
            List<String> dirFiles = collectDirectoryFiles(dockerClient, containerId, targetPath);
            files.addAll(dirFiles);
        } else if ("file".equals(result)) {
            // It's a file
            files.add(targetPath);
        }
    }

}

