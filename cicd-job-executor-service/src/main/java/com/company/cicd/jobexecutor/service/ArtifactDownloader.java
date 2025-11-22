package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.github.dockerjava.api.DockerClient;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.errors.MinioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Paths;
import java.util.List;

/**
 * Service for downloading artifacts from MINIO and making them available in job containers.
 * Downloads artifacts from previous jobs in the pipeline based on needs dependencies.
 */
@Service
public class ArtifactDownloader {

    private static final Logger logger = LoggerFactory.getLogger(ArtifactDownloader.class);

    private final JobExecutionRepository jobExecutionRepository;
    private final MinioClient minioClient;
    private final String bucketName;

    @Autowired
    public ArtifactDownloader(
            JobExecutionRepository jobExecutionRepository,
            @Value("${MINIO_ENDPOINT:http://localhost:9000}") String endpoint,
            @Value("${MINIO_ACCESS_KEY:minioadmin}") String accessKey,
            @Value("${MINIO_SECRET_KEY:minioadmin}") String secretKey,
            @Value("${MINIO_BUCKET:cicd-logs}") String bucketName) {
        this.jobExecutionRepository = jobExecutionRepository;
        this.bucketName = bucketName;

        try {
            this.minioClient = MinioClient.builder()
                    .endpoint(endpoint)
                    .credentials(accessKey, secretKey)
                    .build();
            logger.info("Initialized MINIO client for artifact downloader with endpoint: {}", endpoint);
        } catch (Exception e) {
            logger.error("Failed to initialize MINIO client for artifact downloader: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to initialize MINIO client for artifact downloader", e);
        }
    }

    /**
     * Downloads artifacts from jobs in the needs dependencies and makes them available in the container.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param pipelineName the pipeline name
     * @param runNo the pipeline run number
     * @param needs the list of job names that this job depends on
     * @param workingDirectory the working directory in the container
     * @return true if all artifacts were downloaded successfully, false otherwise
     */
    public boolean downloadArtifactsFromDependencies(DockerClient dockerClient, String containerId,
                                                     String pipelineName, Integer runNo, List<String> needs,
                                                     String workingDirectory) {
        if (needs == null || needs.isEmpty()) {
            logger.debug("No dependencies specified, skipping artifact download");
            return true;
        }

        if (pipelineName == null || runNo == null) {
            logger.warn("Cannot download artifacts: pipelineName or runNo is null");
            return false;
        }

        logger.info("Downloading artifacts from {} dependencies for pipeline: {}, run: {}", 
                needs.size(), pipelineName, runNo);

        boolean allSuccessful = true;
        int downloadedCount = 0;

        for (String dependencyJobName : needs) {
            try {
                // Find the job execution for the dependency
                JobExecution dependencyJob = findDependencyJobExecution(pipelineName, runNo, dependencyJobName);
                
                if (dependencyJob == null) {
                    logger.warn("Dependency job '{}' not found for pipeline: {}, run: {}", 
                            dependencyJobName, pipelineName, runNo);
                    allSuccessful = false;
                    continue;
                }

                // Check if dependency job completed successfully
                if (dependencyJob.getStatus() != ExecutionStatus.SUCCESS) {
                    logger.warn("Dependency job '{}' did not complete successfully (status: {}), skipping artifact download", 
                            dependencyJobName, dependencyJob.getStatus());
                    allSuccessful = false;
                    continue;
                }

                // Get artifact URLs for the dependency job
                List<String> artifactUrls = dependencyJob.getArtifactUrls();
                if (artifactUrls == null || artifactUrls.isEmpty()) {
                    logger.debug("No artifacts found for dependency job '{}'", dependencyJobName);
                    continue;
                }

                // Download and extract artifacts
                int downloaded = downloadAndExtractArtifacts(dockerClient, containerId, artifactUrls, 
                        dependencyJobName, workingDirectory);
                downloadedCount += downloaded;

                logger.info("Downloaded {} artifacts from dependency job '{}'", downloaded, dependencyJobName);

            } catch (Exception e) {
                logger.error("Failed to download artifacts from dependency job '{}': {}", 
                        dependencyJobName, e.getMessage(), e);
                allSuccessful = false;
                // Continue with other dependencies even if one fails
            }
        }

        logger.info("Artifact download completed: {} artifacts downloaded from {} dependencies", 
                downloadedCount, needs.size());

        return allSuccessful;
    }

    /**
     * Finds the job execution for a dependency job.
     * 
     * @param pipelineName the pipeline name
     * @param runNo the pipeline run number
     * @param jobName the job name
     * @return the job execution if found, null otherwise
     */
    private JobExecution findDependencyJobExecution(String pipelineName, Integer runNo, String jobName) {
        try {
            // Search all jobs for the pipeline and filter by job name and run number
            // Since we don't know the stage name, we need to search all stages
            List<JobExecution> allJobs = jobExecutionRepository
                    .findByPipelineNameOrderByStartTimeDesc(pipelineName);
            
            for (JobExecution job : allJobs) {
                if (jobName.equals(job.getJobName())) {
                    // Check if this job belongs to the same run
                    if (job.getStageExecution() != null && 
                        job.getStageExecution().getPipelineExecution() != null &&
                        runNo.equals(job.getStageExecution().getPipelineExecution().getRunNo())) {
                        return job;
                    }
                }
            }
            
            logger.warn("Dependency job '{}' not found for pipeline: {}, run: {}", 
                    jobName, pipelineName, runNo);
            return null;

        } catch (Exception e) {
            logger.error("Error finding dependency job execution for pipeline: {}, run: {}, job: {}: {}", 
                    pipelineName, runNo, jobName, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Downloads and extracts artifacts from MINIO URLs into the container.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param artifactUrls the list of artifact URLs
     * @param sourceJobName the name of the job that produced these artifacts
     * @param workingDirectory the working directory in the container
     * @return the number of artifacts successfully downloaded
     */
    private int downloadAndExtractArtifacts(DockerClient dockerClient, String containerId, 
                                           List<String> artifactUrls, String sourceJobName,
                                           String workingDirectory) {
        if (artifactUrls == null || artifactUrls.isEmpty()) {
            return 0;
        }

        int downloadedCount = 0;
        String basePath = workingDirectory != null && !workingDirectory.isEmpty() 
                ? workingDirectory : "/workspace";

        // Create a directory for artifacts from this dependency job
        // This helps organize artifacts and avoid path conflicts
        String artifactDir = basePath + "/artifacts/" + sourceJobName;

        for (String artifactUrl : artifactUrls) {
            try {
                // Extract MINIO object path from URL
                String objectPath = extractObjectPathFromUrl(artifactUrl);
                if (objectPath == null) {
                    logger.warn("Could not extract object path from artifact URL: {}", artifactUrl);
                    continue;
                }

                // Download artifact from MINIO
                byte[] artifactContent = downloadFromMinio(objectPath);
                if (artifactContent == null) {
                    logger.warn("Failed to download artifact from MINIO: {}", objectPath);
                    continue;
                }

                // Extract relative path from object path
                // Object path format: artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/{relativePath}
                String relativePath = extractRelativePathFromObjectPath(objectPath, sourceJobName);
                
                // Determine destination path in container
                String destinationPath = artifactDir + "/" + relativePath;

                // Copy artifact to container
                copyArtifactToContainer(dockerClient, containerId, artifactContent, destinationPath);

                downloadedCount++;
                logger.debug("Downloaded artifact: {} -> {}", objectPath, destinationPath);

            } catch (Exception e) {
                logger.warn("Failed to download artifact from URL {}: {}", artifactUrl, e.getMessage());
                // Continue with other artifacts even if one fails
            }
        }

        return downloadedCount;
    }

    /**
     * Extracts the MINIO object path from a full artifact URL.
     * URL format: http://minio:9000/bucket/artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/{path}
     * 
     * @param artifactUrl the full artifact URL
     * @return the object path (e.g., "artifacts/pipeline/1/stage/job/file.jar"), or null if extraction fails
     */
    private String extractObjectPathFromUrl(String artifactUrl) {
        if (artifactUrl == null || artifactUrl.isEmpty()) {
            return null;
        }

        try {
            URI uri = new URI(artifactUrl);
            String path = uri.getPath();
            
            // Remove leading slash
            if (path.startsWith("/")) {
                path = path.substring(1);
            }

            // Remove bucket name prefix if present
            // Path format: {bucketName}/artifacts/...
            if (path.startsWith(bucketName + "/")) {
                path = path.substring(bucketName.length() + 1);
            }

            return path;

        } catch (Exception e) {
            logger.warn("Failed to extract object path from URL {}: {}", artifactUrl, e.getMessage());
            return null;
        }
    }

    /**
     * Extracts the relative path from the object path.
     * Object path format: artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/{relativePath}
     * 
     * @param objectPath the full object path
     * @param jobName the job name (to help extract the relative path)
     * @return the relative path (e.g., "build/app.jar")
     */
    private String extractRelativePathFromObjectPath(String objectPath, String jobName) {
        if (objectPath == null || objectPath.isEmpty()) {
            return "";
        }

        // Find the position after the job name in the path
        // Format: artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/{relativePath}
        String searchPattern = "/" + jobName + "/";
        int jobNameIndex = objectPath.indexOf(searchPattern);
        
        if (jobNameIndex >= 0) {
            return objectPath.substring(jobNameIndex + searchPattern.length());
        }

        // Fallback: try to extract the last part of the path
        int lastSlash = objectPath.lastIndexOf('/');
        if (lastSlash >= 0) {
            return objectPath.substring(lastSlash + 1);
        }

        return objectPath;
    }

    /**
     * Downloads an artifact from MINIO.
     * 
     * @param objectPath the MINIO object path
     * @return the artifact content as bytes, or null if download fails
     */
    private byte[] downloadFromMinio(String objectPath) {
        try {
            InputStream inputStream = minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectPath)
                            .build()
            );

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            inputStream.close();
            byte[] content = outputStream.toByteArray();
            logger.debug("Downloaded artifact from MINIO: {} ({} bytes)", objectPath, content.length);
            return content;

        } catch (MinioException e) {
            logger.error("MINIO error downloading artifact {}: {}", objectPath, e.getMessage());
            return null;
        } catch (Exception e) {
            logger.error("Unexpected error downloading artifact {}: {}", objectPath, e.getMessage());
            return null;
        }
    }

    /**
     * Copies an artifact to a Docker container.
     * Uses Docker exec with base64 encoding and printf to write files directly.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param artifactContent the artifact content as bytes
     * @param destinationPath the destination path in the container
     */
    private void copyArtifactToContainer(DockerClient dockerClient, String containerId, 
                                        byte[] artifactContent, String destinationPath) {
        try {
            // Create parent directories if needed
            String parentDir = Paths.get(destinationPath).getParent().toString();
            createDirectoryInContainer(dockerClient, containerId, parentDir);

            // Encode content as base64
            String base64Content = java.util.Base64.getEncoder().encodeToString(artifactContent);
            
            // Write file using base64 decode with printf to avoid shell escaping issues
            // Use printf to write base64 string and pipe to base64 -d
            String command = String.format("printf '%%s' '%s' | base64 -d > %s", 
                    base64Content.replace("'", "'\"'\"'"), destinationPath);
            
            com.github.dockerjava.api.command.ExecCreateCmdResponse execResponse = dockerClient
                    .execCreateCmd(containerId)
                    .withCmd("sh", "-c", command)
                    .withAttachStdout(true)
                    .withAttachStderr(true)
                    .exec();

            dockerClient.execStartCmd(execResponse.getId())
                    .exec(new com.github.dockerjava.api.async.ResultCallback.Adapter<com.github.dockerjava.api.model.Frame>() {
                        @Override
                        public void onComplete() {
                            // File written successfully
                        }
                    }).awaitCompletion();

            logger.debug("Copied artifact to container {} at path: {} ({} bytes)", 
                    containerId, destinationPath, artifactContent.length);

        } catch (Exception e) {
            logger.error("Failed to copy artifact to container {} at path {}: {}", 
                    containerId, destinationPath, e.getMessage(), e);
            throw new RuntimeException("Failed to copy artifact to container", e);
        }
    }

    /**
     * Creates a directory in the container.
     * 
     * @param dockerClient the Docker client
     * @param containerId the container ID
     * @param dirPath the directory path
     */
    private void createDirectoryInContainer(DockerClient dockerClient, String containerId, String dirPath) {
        try {
            // Use exec to create directory
            com.github.dockerjava.api.command.ExecCreateCmdResponse execResponse = dockerClient
                    .execCreateCmd(containerId)
                    .withCmd("mkdir", "-p", dirPath)
                    .withAttachStdout(true)
                    .withAttachStderr(true)
                    .exec();

            dockerClient.execStartCmd(execResponse.getId())
                    .exec(new com.github.dockerjava.api.async.ResultCallback.Adapter<com.github.dockerjava.api.model.Frame>() {
                        @Override
                        public void onComplete() {
                            // Directory created successfully
                        }
                    }).awaitCompletion();

        } catch (Exception e) {
            logger.warn("Failed to create directory {} in container {}: {}", dirPath, containerId, e.getMessage());
            // Continue anyway - the copy operation might still work
        }
    }

}

