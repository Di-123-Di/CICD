package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.errors.MinioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for uploading job execution logs to MINIO object storage
 * and updating the database with log location.
 */
@Service
public class MinioLogStorageService {

    private static final Logger logger = LoggerFactory.getLogger(MinioLogStorageService.class);

    private final JobExecutionRepository jobExecutionRepository;
    private final MinioClient minioClient;
    private final String bucketName;
    @SuppressWarnings("unused")
    private final String minioEndpoint; // Used for logging and potential future use
    private final String minioPublicEndpoint;

    @Autowired
    public MinioLogStorageService(
            JobExecutionRepository jobExecutionRepository,
            @Value("${MINIO_ENDPOINT:http://localhost:9000}") String endpoint,
            @Value("${MINIO_PUBLIC_ENDPOINT:${MINIO_ENDPOINT:http://localhost:9000}}") String publicEndpoint,
            @Value("${MINIO_ACCESS_KEY:minioadmin}") String accessKey,
            @Value("${MINIO_SECRET_KEY:minioadmin}") String secretKey,
            @Value("${MINIO_BUCKET:cicd-logs}") String bucketName) {
        this.jobExecutionRepository = jobExecutionRepository;
        this.bucketName = bucketName;
        this.minioEndpoint = endpoint;
        this.minioPublicEndpoint = publicEndpoint;

        try {
            this.minioClient = MinioClient.builder()
                    .endpoint(endpoint)
                    .credentials(accessKey, secretKey)
                    .build();
            logger.info("Initialized MINIO client with endpoint: {}", endpoint);
        } catch (Exception e) {
            logger.error("Failed to initialize MINIO client: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to initialize MINIO client", e);
        }
    }

    /**
     * Uploads job execution logs to MINIO and updates the database with log
     * location.
     * This method retrieves pipeline information from the database using jobId.
     * 
     * @param jobId  the job ID
     * @param stdout the stdout output from job execution
     * @param stderr the stderr output from job execution
     * @return true if upload and database update were successful, false otherwise
     */
    public boolean uploadLogs(String jobId, String stdout, String stderr) {
        if (jobId == null || jobId.isEmpty()) {
            logger.warn("Cannot upload logs: jobId is null or empty");
            return false;
        }

        // Get job execution from database to retrieve pipeline information
        // Use findByIdWithDetails to eagerly fetch relationships and avoid lazy loading
        // issues
        JobExecution jobExecution = jobExecutionRepository.findByJobIdWithDetails(jobId)
                .orElse(null);

        if (jobExecution == null) {
            logger.warn("Job execution not found for jobId: {}, cannot upload logs", jobId);
            return false;
        }

        String pipelineName = jobExecution.getPipelineName();
        String stageName = jobExecution.getStageName();
        String jobName = jobExecution.getJobName();

        // Get runNo from pipeline execution via stage execution
        Integer runNo = getRunNoFromJobExecution(jobExecution);
        if (runNo == null) {
            logger.warn("Cannot upload logs: runNo is null for jobId: {}", jobId);
            return false;
        }

        return uploadLogs(jobId, pipelineName, runNo, stageName, jobName, stdout, stderr);
    }

    /**
     * Uploads job execution logs to MINIO and updates the database with log
     * location.
     * 
     * @param jobId        the job ID
     * @param pipelineName the pipeline name
     * @param runNo        the pipeline run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @param stdout       the stdout output from job execution
     * @param stderr       the stderr output from job execution
     * @return true if upload and database update were successful, false otherwise
     */
    public boolean uploadLogs(String jobId, String pipelineName, Integer runNo,
            String stageName, String jobName, String stdout, String stderr) {
        if (jobId == null || jobId.isEmpty()) {
            logger.warn("Cannot upload logs: jobId is null or empty");
            return false;
        }

        if (pipelineName == null || pipelineName.isEmpty()) {
            logger.warn("Cannot upload logs: pipelineName is null or empty for jobId: {}", jobId);
            return false;
        }

        if (runNo == null) {
            logger.warn("Cannot upload logs: runNo is null for jobId: {}", jobId);
            return false;
        }

        if (stageName == null || stageName.isEmpty()) {
            logger.warn("Cannot upload logs: stageName is null or empty for jobId: {}", jobId);
            return false;
        }

        if (jobName == null || jobName.isEmpty()) {
            logger.warn("Cannot upload logs: jobName is null or empty for jobId: {}", jobId);
            return false;
        }

        // Build log path: logs/{pipelineName}/{runNo}/{stageName}/{jobName}/
        String logPathPrefix = String.format("logs/%s/%d/%s/%s/",
                sanitizePath(pipelineName), runNo,
                sanitizePath(stageName), sanitizePath(jobName));

        String stdoutPath = logPathPrefix + "stdout.log";
        String stderrPath = logPathPrefix + "stderr.log";

        logger.info("Uploading logs for jobId: {} to MINIO path: {}", jobId, logPathPrefix);

        boolean uploadSuccess = false;
        try {
            // Upload stdout if not empty
            if (stdout != null && !stdout.isEmpty()) {
                uploadToMinio(stdoutPath, stdout);
                logger.debug("Successfully uploaded stdout for jobId: {}", jobId);
            } else {
                logger.debug("Stdout is empty for jobId: {}, skipping upload", jobId);
            }

            // Upload stderr if not empty
            if (stderr != null && !stderr.isEmpty()) {
                uploadToMinio(stderrPath, stderr);
                logger.debug("Successfully uploaded stderr for jobId: {}", jobId);
            } else {
                logger.debug("Stderr is empty for jobId: {}, skipping upload", jobId);
            }

            uploadSuccess = true;
        } catch (Exception e) {
            logger.error("Failed to upload logs to MINIO for jobId: {}: {}", jobId, e.getMessage(), e);
            // Don't throw exception - log upload failure shouldn't block job execution
            return false;
        }

        // Update database with full log URL
        // Priority: stdout.log if exists, otherwise stderr.log if exists
        if (uploadSuccess) {
            try {
                // Determine which log file was actually uploaded
                boolean stdoutUploaded = stdout != null && !stdout.isEmpty();
                boolean stderrUploaded = stderr != null && !stderr.isEmpty();

                String fullLogUrl;
                if (stdoutUploaded) {
                    // Prefer stdout.log if it exists
                    fullLogUrl = buildFullLogUrl(logPathPrefix, "stdout.log");
                    logger.debug("Using stdout.log URL for jobId: {}", jobId);
                } else if (stderrUploaded) {
                    // Fallback to stderr.log if stdout is empty but stderr exists
                    fullLogUrl = buildFullLogUrl(logPathPrefix, "stderr.log");
                    logger.info("Stdout is empty for jobId: {}, using stderr.log URL instead", jobId);
                } else {
                    // Both are empty, still save a URL (pointing to stdout.log for consistency)
                    fullLogUrl = buildFullLogUrl(logPathPrefix, "stdout.log");
                    logger.warn("Both stdout and stderr are empty for jobId: {}, saving stdout.log URL anyway", jobId);
                }

                updateDatabaseLogLocation(jobId, fullLogUrl);
                logger.info("Successfully updated database with log URL for jobId: {}", jobId);
                return true;
            } catch (Exception e) {
                logger.error("Failed to update database with log URL for jobId: {}: {}",
                        jobId, e.getMessage(), e);
                // Logs are uploaded but database update failed - still return false
                return false;
            }
        }

        return false;
    }

    // MINIO upload retry constants
    private static final int MAX_UPLOAD_RETRIES = 3;
    private static final long INITIAL_RETRY_DELAY_MS = 1000L; // 1 second
    private static final int EXPONENTIAL_BACKOFF_MULTIPLIER = 2;

    /**
     * Uploads content to MINIO at the specified path.
     * Retries up to 3 times if time synchronization error occurs.
     * 
     * @param objectPath the MINIO object path
     * @param content    the content to upload
     * @throws Exception if upload fails after retries
     */
    private void uploadToMinio(String objectPath, String content) throws Exception {
        int maxRetries = MAX_UPLOAD_RETRIES;
        long retryDelayMs = INITIAL_RETRY_DELAY_MS;

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                byte[] contentBytes = content.getBytes(StandardCharsets.UTF_8);
                InputStream inputStream = new ByteArrayInputStream(contentBytes);

                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(bucketName)
                                .object(objectPath)
                                .stream(inputStream, contentBytes.length, -1)
                                .contentType("text/plain")
                                .build());

                logger.debug("Successfully uploaded to MINIO: {}", objectPath);
                return; // Success, exit retry loop
            } catch (MinioException e) {
                String errorMsg = e.getMessage();
                boolean isTimeSyncError = errorMsg != null &&
                        errorMsg.contains("time") &&
                        (errorMsg.contains("difference") || errorMsg.contains("too large"));

                if (isTimeSyncError && attempt < maxRetries) {
                    logger.warn("MINIO time synchronization error (attempt {}/{}): {}. Retrying in {}ms...",
                            attempt, maxRetries, errorMsg, retryDelayMs);
                    try {
                        Thread.sleep(retryDelayMs);
                        retryDelayMs *= EXPONENTIAL_BACKOFF_MULTIPLIER; // Exponential backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new Exception("Upload interrupted during retry", ie);
                    }
                    continue; // Retry
                } else {
                    logger.error("MINIO error uploading {}: {}", objectPath, errorMsg);
                    throw new Exception("Failed to upload to MINIO: " + errorMsg, e);
                }
            } catch (Exception e) {
                logger.error("Unexpected error uploading {}: {}", objectPath, e.getMessage());
                throw new Exception("Failed to upload to MINIO: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Updates the job_executions table with the full log URL.
     * 
     * @param jobId  the job ID
     * @param logUrl the full log URL (e.g.,
     *               http://localhost:9000/cicd-logs/logs/pipeline/1/stage/job/stdout.log)
     */
    @Transactional
    private void updateDatabaseLogLocation(String jobId, String logUrl) {
        try {
            // Find job execution by jobId
            JobExecution jobExecution = jobExecutionRepository.findByJobId(jobId)
                    .orElse(null);

            if (jobExecution == null) {
                logger.warn("Job execution not found for jobId: {}, cannot update log URL", jobId);
                return;
            }

            // Update log location with full URL
            jobExecution.setLogLocation(logUrl);
            jobExecutionRepository.save(jobExecution);
            logger.debug("Updated log URL for jobId: {} to {}", jobId, logUrl);
        } catch (Exception e) {
            logger.error("Failed to update log URL in database for jobId: {}: {}",
                    jobId, e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Builds the full MINIO URL for the log location.
     * Uses MINIO_PUBLIC_ENDPOINT for user-accessible URLs (e.g., from browser),
     * which may differ from MINIO_ENDPOINT used for internal pod access.
     * 
     * @param logPathPrefix the log path prefix (e.g., "logs/pipeline/1/stage/job/")
     * @param logFileName   the log file name (e.g., "stdout.log" or "stderr.log")
     * @return the full MINIO URL (e.g.,
     *         "http://localhost:9000/cicd-logs/logs/pipeline/1/stage/job/stdout.log")
     */
    private String buildFullLogUrl(String logPathPrefix, String logFileName) {
        // Remove trailing slash if present
        String cleanPath;
        if (logPathPrefix.endsWith("/")) {
            cleanPath = logPathPrefix.substring(0, logPathPrefix.length() - 1);
        } else {
            cleanPath = logPathPrefix;
        }

        // Build full URL using public endpoint (accessible from browser)
        // MINIO_PUBLIC_ENDPOINT defaults to MINIO_ENDPOINT if not set
        return String.format("%s/%s/%s/%s", minioPublicEndpoint, bucketName, cleanPath, logFileName);
    }

    /**
     * Gets the run number from a job execution by traversing the relationship
     * chain.
     * JobExecution -> StageExecution -> PipelineExecution -> runNo
     * 
     * @param jobExecution the job execution entity
     * @return the run number, or null if not found
     */
    private Integer getRunNoFromJobExecution(JobExecution jobExecution) {
        try {
            StageExecution stageExecution = jobExecution.getStageExecution();
            if (stageExecution == null) {
                logger.warn("StageExecution is null for jobId: {}", jobExecution.getJobId());
                return null;
            }

            PipelineExecution pipelineExecution = stageExecution.getPipelineExecution();
            if (pipelineExecution == null) {
                logger.warn("PipelineExecution is null for jobId: {}", jobExecution.getJobId());
                return null;
            }

            return pipelineExecution.getRunNo();
        } catch (Exception e) {
            logger.error("Failed to get runNo from job execution for jobId: {}: {}",
                    jobExecution.getJobId(), e.getMessage(), e);
            return null;
        }
    }

    /**
     * Sanitizes a path component by replacing invalid characters.
     * This ensures the path is safe for MINIO object storage.
     * 
     * @param pathComponent the path component to sanitize
     * @return the sanitized path component
     */
    protected String sanitizePath(String pathComponent) {
        if (pathComponent == null) {
            return "";
        }
        // Replace characters that might cause issues in file paths
        // Keep alphanumeric, hyphens, underscores, and dots
        return pathComponent.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    /**
     * Uploads artifacts to MINIO and updates the database with artifact URLs.
     * 
     * @param jobId     the job ID
     * @param artifacts list of artifact files to upload
     * @return list of artifact URLs, or empty list if upload fails
     */
    public List<String> uploadArtifacts(String jobId, List<ArtifactFile> artifacts) {
        if (jobId == null || jobId.isEmpty()) {
            logger.warn("Cannot upload artifacts: jobId is null or empty");
            return new ArrayList<>();
        }

        if (artifacts == null || artifacts.isEmpty()) {
            logger.debug("No artifacts to upload for jobId: {}", jobId);
            return new ArrayList<>();
        }

        // Get job execution from database to retrieve pipeline information
        JobExecution jobExecution = jobExecutionRepository.findByJobIdWithDetails(jobId)
                .orElse(null);

        if (jobExecution == null) {
            logger.warn("Job execution not found for jobId: {}, cannot upload artifacts", jobId);
            return new ArrayList<>();
        }

        String pipelineName = jobExecution.getPipelineName();
        String stageName = jobExecution.getStageName();
        String jobName = jobExecution.getJobName();

        // Get runNo from pipeline execution via stage execution
        Integer runNo = getRunNoFromJobExecution(jobExecution);
        if (runNo == null) {
            logger.warn("Cannot upload artifacts: runNo is null for jobId: {}", jobId);
            return new ArrayList<>();
        }

        return uploadArtifacts(jobId, pipelineName, runNo, stageName, jobName, artifacts);
    }

    /**
     * Uploads artifacts to MINIO and updates the database with artifact URLs.
     * 
     * @param jobId        the job ID
     * @param pipelineName the pipeline name
     * @param runNo        the pipeline run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @param artifacts    list of artifact files to upload
     * @return list of artifact URLs
     */
    public List<String> uploadArtifacts(String jobId, String pipelineName, Integer runNo,
            String stageName, String jobName, List<ArtifactFile> artifacts) {
        if (jobId == null || jobId.isEmpty()) {
            logger.warn("Cannot upload artifacts: jobId is null or empty");
            return new ArrayList<>();
        }

        if (artifacts == null || artifacts.isEmpty()) {
            logger.debug("No artifacts to upload for jobId: {}", jobId);
            return new ArrayList<>();
        }

        // Build artifact path prefix:
        // artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/
        String artifactPathPrefix = String.format("artifacts/%s/%d/%s/%s/",
                sanitizePath(pipelineName), runNo,
                sanitizePath(stageName), sanitizePath(jobName));

        logger.info("Uploading {} artifacts for jobId: {} to MINIO path: {}",
                artifacts.size(), jobId, artifactPathPrefix);

        List<String> artifactUrls = new ArrayList<>();

        try {
            for (ArtifactFile artifact : artifacts) {
                try {
                    // Extract relative path from container path
                    String containerPath = artifact.getPath();
                    String relativePath = extractRelativePath(containerPath);

                    // Build MINIO object path
                    String objectPath = artifactPathPrefix + sanitizeArtifactPath(relativePath);

                    // Upload artifact to MINIO
                    uploadArtifactToMinio(objectPath, artifact.getContent());

                    // Build artifact URL
                    String artifactUrl = buildArtifactUrl(artifactPathPrefix, relativePath);
                    artifactUrls.add(artifactUrl);

                    logger.debug("Successfully uploaded artifact: {} to {}", relativePath, objectPath);
                } catch (Exception e) {
                    logger.warn("Failed to upload artifact {} for jobId {}: {}",
                            artifact.getPath(), jobId, e.getMessage());
                    // Continue with other artifacts even if one fails
                }
            }

            // Update database with artifact URLs
            if (!artifactUrls.isEmpty()) {
                try {
                    updateDatabaseArtifactUrls(jobId, artifactUrls);
                    logger.info("Successfully updated database with {} artifact URLs for jobId: {}",
                            artifactUrls.size(), jobId);
                } catch (Exception e) {
                    logger.error("Failed to update database with artifact URLs for jobId: {}: {}",
                            jobId, e.getMessage(), e);
                    // Artifacts are uploaded but database update failed
                }
            }

        } catch (Exception e) {
            logger.error("Failed to upload artifacts to MINIO for jobId: {}: {}",
                    jobId, e.getMessage(), e);
            // Don't throw exception - artifact upload failure shouldn't block job execution
        }

        return artifactUrls;
    }

    /**
     * Uploads an artifact file to MINIO.
     * 
     * @param objectPath the MINIO object path
     * @param content    the file content as bytes
     * @throws Exception if upload fails
     */
    private void uploadArtifactToMinio(String objectPath, byte[] content) throws Exception {
        try {
            InputStream inputStream = new ByteArrayInputStream(content);

            // Determine content type based on file extension
            String contentType = determineContentType(objectPath);

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectPath)
                            .stream(inputStream, content.length, -1)
                            .contentType(contentType)
                            .build());

            logger.debug("Successfully uploaded artifact to MINIO: {}", objectPath);
        } catch (MinioException e) {
            logger.error("MINIO error uploading artifact {}: {}", objectPath, e.getMessage());
            throw new Exception("Failed to upload artifact to MINIO: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error uploading artifact {}: {}", objectPath, e.getMessage());
            throw new Exception("Failed to upload artifact to MINIO: " + e.getMessage(), e);
        }
    }

    /**
     * Determines content type based on file extension.
     */
    private String determineContentType(String filePath) {
        if (filePath == null) {
            return "application/octet-stream";
        }

        String lowerPath = filePath.toLowerCase(java.util.Locale.ROOT);
        if (lowerPath.endsWith(".jar") || lowerPath.endsWith(".war") || lowerPath.endsWith(".ear")) {
            return "application/java-archive";
        } else if (lowerPath.endsWith(".zip")) {
            return "application/zip";
        } else if (lowerPath.endsWith(".tar") || lowerPath.endsWith(".tar.gz")) {
            return "application/x-tar";
        } else if (lowerPath.endsWith(".html") || lowerPath.endsWith(".htm")) {
            return "text/html";
        } else if (lowerPath.endsWith(".xml")) {
            return "application/xml";
        } else if (lowerPath.endsWith(".json")) {
            return "application/json";
        } else if (lowerPath.endsWith(".txt") || lowerPath.endsWith(".log")) {
            return "text/plain";
        } else if (lowerPath.endsWith(".pdf")) {
            return "application/pdf";
        } else {
            return "application/octet-stream";
        }
    }

    /**
     * Extracts relative path from container path.
     * Removes working directory prefix if present.
     */
    private String extractRelativePath(String containerPath) {
        if (containerPath == null) {
            return "";
        }

        // Remove common working directory prefixes
        String[] prefixes = { "/workspace/", "/workspace", "/tmp/", "/tmp" };
        for (String prefix : prefixes) {
            if (containerPath.startsWith(prefix)) {
                return containerPath.substring(prefix.length());
            }
        }

        return containerPath;
    }

    /**
     * Sanitizes artifact path for MINIO storage.
     * Preserves directory structure but sanitizes each component.
     */
    private String sanitizeArtifactPath(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return "artifact";
        }

        // Split path and sanitize each component
        String[] parts = relativePath.split("/");
        List<String> sanitizedParts = new ArrayList<>();
        for (String part : parts) {
            if (!part.isEmpty()) {
                sanitizedParts.add(sanitizePath(part));
            }
        }

        return String.join("/", sanitizedParts);
    }

    /**
     * Builds the full MINIO URL for an artifact.
     */
    private String buildArtifactUrl(String artifactPathPrefix, String relativePath) {
        String sanitizedPath = sanitizeArtifactPath(relativePath);
        String objectPath = artifactPathPrefix + sanitizedPath;

        // Build full URL using public endpoint
        return String.format("%s/%s/%s", minioPublicEndpoint, bucketName, objectPath);
    }

    /**
     * Updates the job_executions table with artifact URLs.
     * 
     * @param jobId        the job ID
     * @param artifactUrls the list of artifact URLs
     */
    @Transactional
    private void updateDatabaseArtifactUrls(String jobId, List<String> artifactUrls) {
        try {
            // Find job execution by jobId
            JobExecution jobExecution = jobExecutionRepository.findByJobId(jobId)
                    .orElse(null);

            if (jobExecution == null) {
                logger.warn("Job execution not found for jobId: {}, cannot update artifact URLs", jobId);
                return;
            }

            // Update artifact URLs (stored as JSON array)
            jobExecution.setArtifactUrls(artifactUrls);
            jobExecutionRepository.save(jobExecution);
            logger.debug("Updated artifact URLs for jobId: {} with {} URLs", jobId, artifactUrls.size());
        } catch (Exception e) {
            logger.error("Failed to update artifact URLs in database for jobId: {}: {}",
                    jobId, e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Represents an artifact file with its path and content.
     */
    public static class ArtifactFile {
        private final String path;
        private final byte[] content;

        @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
        public ArtifactFile(String path, byte[] content) {
            this.path = path;
            if (content != null) {
                this.content = content.clone();
            } else {
                this.content = null;
            }
        }

        public String getPath() {
            return path;
        }

        @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP")
        public byte[] getContent() {
            if (content != null) {
                return content.clone();
            } else {
                return new byte[0];
            }
        }
    }
}
