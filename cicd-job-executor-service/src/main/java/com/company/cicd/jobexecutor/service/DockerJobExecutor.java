package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.command.CreateContainerResponse;
import com.github.dockerjava.api.command.ExecCreateCmdResponse;
import com.github.dockerjava.api.command.PullImageCmd;
import com.github.dockerjava.api.command.PullImageResultCallback;
import com.github.dockerjava.api.exception.NotFoundException;
import com.github.dockerjava.api.model.Bind;
import com.github.dockerjava.api.model.Volume;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.transport.DockerHttpClient;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import java.time.Duration;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.company.cicd.common.util.TimeUtil;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Service for executing jobs using Docker containers.
 */
@Service
public class DockerJobExecutor {

    private static final Logger logger = LoggerFactory.getLogger(DockerJobExecutor.class);

    // HTTP client configuration constants
    private static final int MAX_CONNECTIONS = 100;
    private static final int CONNECTION_TIMEOUT_SECONDS = 30;
    private static final int RESPONSE_TIMEOUT_MINUTES = 10;

    // Image pull and container creation constants
    private static final long IMAGE_STABILIZATION_DELAY_MS = 300L;
    private static final long CONTAINER_CREATE_TIMEOUT_MS = 60000L;
    private static final int CONTAINER_CREATE_MAX_RETRIES = 3;

    // Image polling constants
    private static final long MAX_POLL_WAIT_MS = 10L * 60L * 1000L; // 10 minutes
    private static final long INITIAL_POLL_INTERVAL_MS = 500L;
    private static final long MAX_POLL_INTERVAL_MS = 2000L;
    private static final int POLL_LOG_INTERVAL = 10;

    // Container creation retry constants
    private static final long INITIAL_BACKOFF_MS = 500L;
    private static final long MAX_BACKOFF_MS = 2000L;

    private final DockerClient dockerClient;
    private final MinioLogStorageService minioLogStorageService;
    private final ArtifactCollector artifactCollector;
    private final ArtifactDownloader artifactDownloader;
    private final JobExecutionRepository jobExecutionRepository;

    /**
     * Constructor for Spring dependency injection.
     * MINIO log storage service is optional - if not available, log uploads will be
     * skipped.
     * 
     * @param minioLogStorageService the MINIO log storage service (optional)
     * @param artifactCollector the artifact collector service
     * @param artifactDownloader the artifact downloader service
     * @param jobExecutionRepository the job execution repository
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public DockerJobExecutor(MinioLogStorageService minioLogStorageService, ArtifactCollector artifactCollector,
                            ArtifactDownloader artifactDownloader, JobExecutionRepository jobExecutionRepository) {
        // Use modern HTTP client to avoid Jersey fallback hangs
        DefaultDockerClientConfig config = DefaultDockerClientConfig.createDefaultConfigBuilder().build();
        DockerHttpClient httpClient = new ApacheDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .maxConnections(MAX_CONNECTIONS)
                .connectionTimeout(Duration.ofSeconds(CONNECTION_TIMEOUT_SECONDS))
                .responseTimeout(Duration.ofMinutes(RESPONSE_TIMEOUT_MINUTES))
                .build();
        this.dockerClient = DockerClientImpl.getInstance(config, httpClient);
        this.minioLogStorageService = minioLogStorageService;
        this.artifactCollector = artifactCollector;
        this.artifactDownloader = artifactDownloader;
        this.jobExecutionRepository = jobExecutionRepository;
        if (minioLogStorageService != null) {
            logger.info("MINIO log storage service initialized");
        } else {
            logger.info("MINIO log storage service not available, log uploads will be skipped");
        }
    }

    // Constructor for testing with dependency injection
    // Note: DockerClient is an interface and typically immutable, so no defensive
    // copy needed
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public DockerJobExecutor(DockerClient dockerClient) {
        if (dockerClient != null) {
            this.dockerClient = dockerClient;
        } else {
            DefaultDockerClientConfig config = DefaultDockerClientConfig.createDefaultConfigBuilder().build();
            DockerHttpClient httpClient = new ApacheDockerHttpClient.Builder()
                    .dockerHost(config.getDockerHost())
                    .sslConfig(config.getSSLConfig())
                    .maxConnections(MAX_CONNECTIONS)
                    .connectionTimeout(Duration.ofSeconds(CONNECTION_TIMEOUT_SECONDS))
                    .responseTimeout(Duration.ofMinutes(RESPONSE_TIMEOUT_MINUTES))
                    .build();
            this.dockerClient = DockerClientImpl.getInstance(config, httpClient);
        }
        this.minioLogStorageService = null; // For testing without MINIO
        this.artifactCollector = null; // For testing without artifact collector
        this.artifactDownloader = null; // For testing without artifact downloader
        this.jobExecutionRepository = null; // For testing without repository
    }

    /**
     * Execute a job in a Docker container synchronously (for sequential execution).
     *
     * @param request the job execution request
     * @return JobExecutionResponse containing the execution result
     */
    public JobExecutionResponse executeJobSync(JobExecutionRequest request) {
        // Validate request is not null
        if (request == null) {
            JobExecutionResponse errorResponse = new JobExecutionResponse("unknown", JobStatus.FAILED);
            errorResponse.setMessage("JobExecutionRequest cannot be null");
            return errorResponse;
        }

        JobExecutionResponse response = new JobExecutionResponse(request.getJobId(), JobStatus.RUNNING);
        response.setStartTime(TimeUtil.now());

        try {
            logger.info("Starting sequential job execution for jobId: {}", request.getJobId());

            // Create and start container (container will execute script directly)
            String containerId = createAndStartContainer(request);
            response.setMessage("Container created and started");

            // Download artifacts from dependency jobs before executing script
            downloadArtifactsFromDependencies(containerId, request);

            // Get execution results from container logs and exit code
            JobExecutionResponse executionResult = executeScriptInContainer(containerId, request);

            // Merge results
            response.setStatus(executionResult.getStatus());
            response.setExitCode(executionResult.getExitCode());
            response.setOutput(executionResult.getOutput());
            response.setError(executionResult.getError());
            response.setMessage(executionResult.getMessage());

            // Upload logs to MINIO (for both successful and failed jobs)
            uploadLogsToMinio(request.getJobId(), executionResult.getOutput(), executionResult.getError());

            // Collect and upload artifacts if job succeeded
            if (executionResult.getStatus() == JobStatus.SUCCESS) {
                collectAndUploadArtifacts(containerId, request);
            }

            // Clean up container
            cleanupContainer(containerId);

            response.setEndTime(TimeUtil.now());
            logger.info("Sequential job execution completed for jobId: {}, status: {}",
                    request.getJobId(), response.getStatus());

        } catch (Exception e) {
            logger.error("Error executing job {}: {}", request.getJobId(), e.getMessage(), e);
            response.setStatus(JobStatus.FAILED);
            response.setError(e.getMessage());
            response.setEndTime(TimeUtil.now());

            // Try to upload logs even if job execution failed
            // Use empty strings if output/error are null
            String outputForUpload;
            if (response.getOutput() != null) {
                outputForUpload = response.getOutput();
            } else {
                outputForUpload = "";
            }
            String errorForUpload;
            if (response.getError() != null) {
                errorForUpload = response.getError();
            } else {
                errorForUpload = e.getMessage();
            }
            uploadLogsToMinio(request.getJobId(), outputForUpload, errorForUpload);
        }

        return response;
    }

    /**
     * Create and start a Docker container for job execution.
     */
    private String createAndStartContainer(JobExecutionRequest request) {
        try {
            // Create container with volume mounts
            List<String> script = request.getScript();
            if (script == null || script.isEmpty()) {
                throw new IllegalArgumentException("Script cannot be null or empty");
            }

            // Pull image if it doesn't exist locally
            pullImageIfNeeded(request.getImage());

            // Image stabilization: verify image present and give daemon a brief moment
            logger.debug("Post-pull stabilization: inspecting image {}", request.getImage());
            try {
                dockerClient.inspectImageCmd(request.getImage()).exec();
            } catch (RuntimeException e) {
                logger.warn("Image {} inspection failed after pull: {}", request.getImage(), e.getMessage());
            } catch (Exception e) {
                logger.warn("Image {} inspection failed after pull: {}", request.getImage(), e.getMessage());
            }
            try {
                logger.debug("Post-pull stabilization: short sleep before create");
                Thread.sleep(IMAGE_STABILIZATION_DELAY_MS); // brief backoff to avoid pull→create edge hangs
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }

            logger.info("Creating container for job {} with image: {}", request.getJobId(), request.getImage());

            // Generate unique container name with timestamp to avoid conflicts
            String containerName = "job-executor-" + request.getJobId() + "-" + System.currentTimeMillis();

            // IMPORTANT: Keep container running with tail -f /dev/null
            // Actual script will be executed via docker exec
            // This ensures container stays alive for artifact collection
            CreateContainerCmd containerCmd = dockerClient.createContainerCmd(request.getImage())
                    .withName(containerName)
                    .withWorkingDir(getWorkingDirectory(request))
                    .withEnv(getEnvironmentVariables(request))
                    .withCmd("tail", "-f", "/dev/null") // Keep container alive
                    .withTty(false)
                    .withStdinOpen(false);

            // Add volume mounts if specified using HostConfig
            List<Bind> binds = getVolumeBinds(request);
            logger.info("Volume mounts for job {}: {}", request.getJobId(), request.getVolumeMounts());
            logger.info("Generated {} binds for job {}", binds.size(), request.getJobId());

            if (!binds.isEmpty()) {
                // Use HostConfig instead of deprecated withBinds method
                containerCmd.withHostConfig(new com.github.dockerjava.api.model.HostConfig()
                        .withBinds(binds));
                logger.info("Adding {} volume mounts for job {}", binds.size(), request.getJobId());
            } else {
                logger.warn("No volume mounts configured for job {}", request.getJobId());
            }

            logger.info("Executing container creation command for job {}", request.getJobId());

            // Execute create with timeout and limited retries to avoid indefinite hangs
            CreateContainerResponse container = createWithRetry(containerCmd, CONTAINER_CREATE_TIMEOUT_MS,
                    CONTAINER_CREATE_MAX_RETRIES);
            String containerId = container.getId();
            logger.info("Container {} created successfully for job {}", containerId, request.getJobId());

            // Start container
            logger.info("Starting container {} for job {}", containerId, request.getJobId());
            dockerClient.startContainerCmd(containerId).exec();

            logger.info("Container {} created and started for job {}", containerId, request.getJobId());
            return containerId;

        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            logger.error("Failed to create container for job {}: {}", request.getJobId(), e.getMessage());
            throw e;
        } catch (Exception e) {
            // Wrap checked exceptions in RuntimeException
            logger.error("Failed to create container for job {}: {}", request.getJobId(), e.getMessage());
            throw new RuntimeException("Failed to create Docker container", e);
        }
    }

    /**
     * Execute the script in the running container using Docker Exec.
     * Container remains running after script completion for artifact collection.
     */
    private JobExecutionResponse executeScriptInContainer(String containerId, JobExecutionRequest request) {
        JobExecutionResponse response = new JobExecutionResponse(request.getJobId(), JobStatus.RUNNING);

        try {
            // Prepare the command - join script lines with && and execute via bash
            List<String> script = request.getScript();
            logger.info("DEBUG DockerJobExecutor: job {} has script list: {}", request.getJobId(), script);
            String scriptCommand = String.join(" && ", script);
            logger.info("DEBUG DockerJobExecutor: job {} joined command: {}", request.getJobId(), scriptCommand);

            // Create exec command to run script in the container
            ExecCreateCmdResponse execCreateResponse = dockerClient.execCreateCmd(containerId)
                    .withCmd("sh", "-c", scriptCommand)
                    .withAttachStdout(true)
                    .withAttachStderr(true)
                    .withWorkingDir(getWorkingDirectory(request))
                    .exec();

            logger.info("Created exec {} for container {} job {}", 
                    execCreateResponse.getId(), containerId, request.getJobId());

            // Collect output using StringBuilder
            StringBuilder output = new StringBuilder();
            StringBuilder error = new StringBuilder();

            // Execute and collect output in real-time
            dockerClient.execStartCmd(execCreateResponse.getId())
                    .exec(new com.github.dockerjava.api.async.ResultCallback.Adapter<com.github.dockerjava.api.model.Frame>() {
                        @Override
                        public void onNext(com.github.dockerjava.api.model.Frame item) {
                            String content = new String(item.getPayload(), StandardCharsets.UTF_8);
                            if (item.getStreamType() == com.github.dockerjava.api.model.StreamType.STDOUT) {
                                output.append(content);
                                // Print to stdout in real-time
                                System.out.print(content);
                            } else if (item.getStreamType() == com.github.dockerjava.api.model.StreamType.STDERR) {
                                error.append(content);
                                // Print to stderr in real-time
                                System.err.print(content);
                            }
                        }
                    }).awaitCompletion();

            // Get exec exit code
            com.github.dockerjava.api.command.InspectExecResponse execInspect = 
                    dockerClient.inspectExecCmd(execCreateResponse.getId()).exec();
            Integer exitCode = null;
            if (execInspect.getExitCodeLong() != null) {
                exitCode = execInspect.getExitCodeLong().intValue();
            }

            // Set response based on exit code
            if (exitCode == null || exitCode != 0) {
                response.setStatus(JobStatus.FAILED);
                response.setMessage("Job execution failed with exit code: " + exitCode);
            } else {
                response.setStatus(JobStatus.SUCCESS);
                response.setMessage("Job executed successfully");
            }

            response.setExitCode(exitCode);
            response.setOutput(output.toString());
            response.setError(error.toString());

            logger.info("Script execution completed for job {}, exit code: {}, container {} is still running",
                    request.getJobId(), exitCode, containerId);

        } catch (RuntimeException | InterruptedException e) {
            logger.error("Error executing script in container {} for job {}: {}",
                    containerId, request.getJobId(), e.getMessage());
            response.setStatus(JobStatus.FAILED);
            response.setError(e.getMessage());
            response.setMessage("Script execution failed: " + e.getMessage());
        }

        return response;
    }

    /**
     * Clean up the Docker container with improved error handling.
     */
    private void cleanupContainer(String containerId) {
        try {
            // Check if container exists and get its status
            com.github.dockerjava.api.command.InspectContainerResponse container = dockerClient
                    .inspectContainerCmd(containerId).exec();
            String containerStatus = container.getState().getStatus();

            logger.debug("Container {} status: {}", containerId, containerStatus);

            // Only stop if container is running
            if ("running".equals(containerStatus)) {
                try {
                    dockerClient.stopContainerCmd(containerId).exec();
                    logger.debug("Stopped container: {}", containerId);
                } catch (Exception e) {
                    logger.warn("Failed to stop container {}: {}", containerId, e.getMessage());
                }
            } else {
                logger.debug("Container {} is not running (status: {}), skipping stop", containerId, containerStatus);
            }

            // Remove container (force remove if needed)
            try {
                dockerClient.removeContainerCmd(containerId).exec();
                logger.info("Container {} removed successfully", containerId);
            } catch (Exception e) {
                // If normal remove fails, try force remove
                if (e.getMessage() != null && e.getMessage().contains("304")) {
                    logger.debug("Container {} already removed or not found (304 error)", containerId);
                } else {
                    logger.warn("Failed to remove container {}, trying force remove: {}", containerId, e.getMessage());
                    try {
                        dockerClient.removeContainerCmd(containerId).withForce(true).exec();
                        logger.info("Container {} force removed successfully", containerId);
                    } catch (Exception forceException) {
                        logger.warn("Failed to force remove container {}: {}", containerId,
                                forceException.getMessage());
                    }
                }
            }

        } catch (Exception e) {
            // Handle specific Docker API errors
            if (e.getMessage() != null) {
                if (e.getMessage().contains("304")) {
                    logger.debug("Container {} cleanup skipped - container not found or already removed (304)",
                            containerId);
                } else if (e.getMessage().contains("404")) {
                    logger.debug("Container {} not found (404) - may have been already cleaned up", containerId);
                } else {
                    logger.warn("Failed to clean up container {}: {}", containerId, e.getMessage());
                }
            } else {
                logger.warn("Failed to clean up container {}: {}", containerId, e.getClass().getSimpleName());
            }
        }
    }

    /**
     * Get working directory from request or return default.
     */
    private String getWorkingDirectory(JobExecutionRequest request) {
        // Always use the container path as the working directory when binds are
        // present.
        // For our jobs, the container workspace is mounted at /workspace.
        if (request.getVolumeMounts() != null && request.getVolumeMounts().containsValue("/workspace")) {
            return "/workspace";
        }
        // Default to /workspace to ensure a valid container path even if no mounts
        // provided
        return "/workspace";
    }

    /**
     * Get environment variables from request or return empty array.
     * Checks both 'environment' and 'environmentVariables' fields.
     */
    private String[] getEnvironmentVariables(JobExecutionRequest request) {
        Map<String, String> envVars = new java.util.HashMap<>();
        
        // Add environment variables from 'environment' field
        if (request.getEnvironment() != null) {
            envVars.putAll(request.getEnvironment());
        }
        
        // Add environment variables from 'environmentVariables' field
        if (request.getEnvironmentVariables() != null) {
            envVars.putAll(request.getEnvironmentVariables());
        }
        
        if (!envVars.isEmpty()) {
            return envVars.entrySet().stream()
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .toArray(String[]::new);
        }
        return new String[0];
    }

    /**
     * Get volume binds from request or return empty list.
     */
    private List<Bind> getVolumeBinds(JobExecutionRequest request) {
        List<Bind> binds = new ArrayList<>();

        if (request.getVolumeMounts() != null) {
            for (Map.Entry<String, String> mount : request.getVolumeMounts().entrySet()) {
                String hostPath = mount.getKey();
                String containerPath = mount.getValue();

                try {
                    Bind bind = new Bind(hostPath, new Volume(containerPath));
                    binds.add(bind);
                    logger.debug("Added volume mount: {} -> {}", hostPath, containerPath);
                } catch (Exception e) {
                    logger.warn("Failed to create volume mount {} -> {}: {}",
                            hostPath, containerPath, e.getMessage());
                }
            }
        }

        return binds;
    }

    /**
     * Pull Docker image if it doesn't exist locally.
     * Uses async pull + inspect polling for robust behavior (works in Docker
     * Desktop and K8s DinD).
     * 
     * @param imageName the name of the image to pull
     * @throws RuntimeException if image pull fails
     */
    private void pullImageIfNeeded(String imageName) {
        try {
            // Check if image exists locally by trying to inspect it
            try {
                dockerClient.inspectImageCmd(imageName).exec();
                logger.info("Image {} already exists locally, skipping pull", imageName);
                return;
            } catch (NotFoundException e) {
                logger.info("Image {} not found locally, pulling from registry", imageName);
            }

            // Start async pull (don't block on awaitCompletion)
            logger.info("Starting async pull for image: {}", imageName);
            PullImageCmd pullImageCmd = dockerClient.pullImageCmd(imageName);

            // Track pull failure state
            final boolean[] pullFailed = { false };
            final Throwable[] pullError = { null };

            // Start pull in background (callback only logs progress, doesn't block)
            PullImageResultCallback callback = new PullImageResultCallback() {
                @Override
                public void onNext(com.github.dockerjava.api.model.PullResponseItem item) {
                    // Pull progress logging removed
                }

                @Override
                public void onComplete() {
                    logger.info("Pull stream completed for image: {}", imageName);
                }

                @Override
                public void onError(Throwable throwable) {
                    logger.error("Pull stream error for image {}: {}", imageName, throwable.getMessage());
                    pullFailed[0] = true;
                    pullError[0] = throwable;
                }
            };

            // Start async pull (don't awaitCompletion - it may hang)
            logger.info("Executing async pull command for image: {}", imageName);
            pullImageCmd.exec(callback);
            logger.info("Async pull command executed, starting polling for image availability");

            // Poll inspectImage until available or timeout
            // This works in both Docker Desktop and K8s DinD
            long startTime = System.currentTimeMillis();
            boolean imageReady = false;
            long pollIntervalMs = INITIAL_POLL_INTERVAL_MS;

            logger.info("Polling for image availability: {}", imageName);
            int pollAttempts = 0;
            while (System.currentTimeMillis() - startTime < MAX_POLL_WAIT_MS) {
                // Check if pull failed - if so, stop polling immediately
                if (pullFailed[0]) {
                    logger.error("Image pull failed for {}, stopping polling", imageName);
                    RuntimeException pullException;
                    if (pullError[0] != null) {
                        if (pullError[0] instanceof RuntimeException) {
                            pullException = (RuntimeException) pullError[0];
                        } else {
                            pullException = new RuntimeException("Pull failed", pullError[0]);
                        }
                    } else {
                        pullException = new RuntimeException("Pull failed");
                    }
                    throw new RuntimeException("Failed to pull Docker image: " + imageName, pullException);
                }

                pollAttempts++;
                try {
                    boolean shouldLogInfo = pollAttempts == 1 || pollAttempts % POLL_LOG_INTERVAL == 0;
                    if (shouldLogInfo) {
                        // Log first attempt and every 10th attempt to avoid spam
                        logger.info("Poll attempt {}: inspecting image {}", pollAttempts, imageName);
                    } else {
                        logger.debug("Poll attempt {}: inspecting image {}", pollAttempts, imageName);
                    }
                    dockerClient.inspectImageCmd(imageName).exec();
                    imageReady = true;
                    long elapsedMs = System.currentTimeMillis() - startTime;
                    logger.info("Successfully pulled image: {}", imageName);
                    logger.info("Image {} available after {}ms ({} attempts)", imageName,
                            elapsedMs, pollAttempts);
                    break;
                } catch (NotFoundException e) {
                    // Image not ready yet, continue polling
                    boolean shouldLogInfo = pollAttempts % POLL_LOG_INTERVAL == 0;
                    if (shouldLogInfo) {
                        logger.info("Poll attempt {}: Image {} not ready yet, continuing...",
                                pollAttempts, imageName);
                    } else {
                        logger.debug("Poll attempt {}: Image {} not ready yet, polling again in {}ms",
                                pollAttempts, imageName, pollIntervalMs);
                    }
                } catch (Exception e) {
                    logger.warn("Poll attempt {}: Inspect check failed (may be transient): {}",
                            pollAttempts, e.getMessage(), e);
                }

                try {
                    Thread.sleep(pollIntervalMs);
                    // Exponential backoff up to max interval
                    pollIntervalMs = Math.min(pollIntervalMs * 2, MAX_POLL_INTERVAL_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    logger.warn("Polling interrupted for image: {}", imageName);
                    break;
                }
            }

            // Final verification - only if pull didn't fail
            if (!imageReady && !pullFailed[0]) {
                try {
                    dockerClient.inspectImageCmd(imageName).exec();
                    imageReady = true;
                    logger.info("Image {} available on final check", imageName);
                } catch (Exception finalEx) {
                    logger.error("Image {} not available after {}ms of polling",
                            imageName, MAX_POLL_WAIT_MS);
                    throw new RuntimeException("Failed to pull Docker image: " + imageName +
                            " (timeout after " + MAX_POLL_WAIT_MS + "ms)", finalEx);
                }
            } else if (!imageReady && pullFailed[0]) {
                // Pull failed during polling, exception should have been thrown
                // but handle edge case where we exited the loop without checking
                RuntimeException pullException;
                if (pullError[0] != null) {
                    if (pullError[0] instanceof RuntimeException) {
                        pullException = (RuntimeException) pullError[0];
                    } else {
                        pullException = new RuntimeException("Pull failed", pullError[0]);
                    }
                } else {
                    pullException = new RuntimeException("Pull failed");
                }
                throw new RuntimeException("Failed to pull Docker image: " + imageName, pullException);
            }

        } catch (RuntimeException e) {
            // Re-throw our own exceptions
            throw e;
        } catch (Exception e) {
            logger.error("Failed to pull image {}: {}", imageName, e.getMessage());
            throw new RuntimeException("Failed to pull Docker image: " + imageName, e);
        }
    }

    /**
     * Run container create with a timeout and limited retries with backoff.
     */
    private CreateContainerResponse createWithRetry(CreateContainerCmd containerCmd,
            long timeoutMs,
            int maxRetries) {
        int attempt = 0;
        long backoffMs = INITIAL_BACKOFF_MS;
        Exception lastException = null;

        while (attempt <= maxRetries) {
            attempt++;
            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                Callable<CreateContainerResponse> task = containerCmd::exec;
                Future<CreateContainerResponse> future = executor.submit(task);
                return future.get(timeoutMs, TimeUnit.MILLISECONDS);
            } catch (TimeoutException te) {
                lastException = te;
                logger.warn("Timed out creating container (attempt {}/{}), will retry after {} ms",
                        attempt, maxRetries + 1, backoffMs);
            } catch (Exception e) {
                lastException = e;
                logger.warn("Create container failed on attempt {}/{}: {}",
                        attempt, maxRetries + 1, e.getMessage());
            } finally {
                executor.shutdownNow();
            }

            try {
                Thread.sleep(backoffMs);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            backoffMs = Math.min(backoffMs * 2, MAX_BACKOFF_MS);
        }

        throw new RuntimeException("Failed to create Docker container within timeout", lastException);
    }

    /**
     * Uploads job execution logs to MINIO.
     * This method handles errors gracefully and does not block job execution.
     * 
     * @param jobId  the job ID
     * @param stdout the stdout output
     * @param stderr the stderr output
     */
    private void uploadLogsToMinio(String jobId, String stdout, String stderr) {
        if (minioLogStorageService == null) {
            logger.debug("MINIO log storage service is not available, skipping log upload for jobId: {}", jobId);
            return;
        }

        try {
            boolean success = minioLogStorageService.uploadLogs(jobId, stdout, stderr);
            if (success) {
                logger.info("Successfully uploaded logs to MINIO for jobId: {}", jobId);
            } else {
                logger.warn("Failed to upload logs to MINIO for jobId: {} (non-fatal)", jobId);
            }
        } catch (Exception e) {
            // Log error but don't throw exception - log upload failure shouldn't block job
            // execution
            logger.error("Error uploading logs to MINIO for jobId: {}: {} (non-fatal)",
                    jobId, e.getMessage(), e);
        }
    }

    /**
     * Downloads artifacts from dependency jobs before executing the current job.
     * This method handles errors gracefully and does not block job execution.
     * 
     * @param containerId the container ID
     * @param request the job execution request
     */
    private void downloadArtifactsFromDependencies(String containerId, JobExecutionRequest request) {
        if (artifactDownloader == null) {
            logger.debug("Artifact downloader service is not available, skipping artifact download for jobId: {}", 
                    request.getJobId());
            return;
        }

        List<String> needs = request.getNeeds();
        if (needs == null || needs.isEmpty()) {
            logger.debug("No dependencies specified, skipping artifact download for jobId: {}", 
                    request.getJobId());
            return;
        }

        try {
            // Get pipeline information from database to retrieve runNo
            Integer runNo = getRunNoFromJobId(request.getJobId());
            if (runNo == null) {
                logger.warn("Cannot download artifacts: runNo is null for jobId: {}", request.getJobId());
                return;
            }

            String pipelineName = request.getPipelineName();
            if (pipelineName == null || pipelineName.isEmpty()) {
                logger.warn("Cannot download artifacts: pipelineName is null or empty for jobId: {}", 
                        request.getJobId());
                return;
            }

            String workingDirectory = getWorkingDirectory(request);

            // Download artifacts from dependencies
            boolean success = artifactDownloader.downloadArtifactsFromDependencies(
                    dockerClient, containerId, pipelineName, runNo, needs, workingDirectory);

            if (success) {
                logger.info("Successfully downloaded artifacts from dependencies for jobId: {}", request.getJobId());
            } else {
                logger.warn("Some artifacts failed to download for jobId: {} (non-fatal)", request.getJobId());
            }

        } catch (Exception e) {
            // Log error but don't throw exception - artifact download failure shouldn't block job execution
            logger.error("Error downloading artifacts from dependencies for jobId: {}: {} (non-fatal)", 
                    request.getJobId(), e.getMessage(), e);
        }
    }

    /**
     * Gets the run number from a job ID by querying the database.
     * 
     * @param jobId the job ID
     * @return the run number, or null if not found
     */
    private Integer getRunNoFromJobId(String jobId) {
        if (jobExecutionRepository == null) {
            logger.warn("Job execution repository not available, cannot get runNo from jobId: {}", jobId);
            return null;
        }

        try {
            JobExecution jobExecution = jobExecutionRepository.findByJobIdWithDetails(jobId)
                    .orElse(null);

            if (jobExecution == null) {
                logger.warn("Job execution not found for jobId: {}", jobId);
                return null;
            }

            if (jobExecution.getStageExecution() == null) {
                logger.warn("Stage execution is null for jobId: {}", jobId);
                return null;
            }

            if (jobExecution.getStageExecution().getPipelineExecution() == null) {
                logger.warn("Pipeline execution is null for jobId: {}", jobId);
                return null;
            }

            return jobExecution.getStageExecution().getPipelineExecution().getRunNo();

        } catch (Exception e) {
            logger.error("Failed to get runNo from jobId {}: {}", jobId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Collects and uploads artifacts from the container.
     * This method handles errors gracefully and does not block job execution.
     * 
     * @param containerId the container ID
     * @param request the job execution request
     */
    private void collectAndUploadArtifacts(String containerId, JobExecutionRequest request) {
        if (artifactCollector == null) {
            logger.debug("Artifact collector is not available, skipping artifact collection for jobId: {}", 
                    request.getJobId());
            return;
        }

        if (minioLogStorageService == null) {
            logger.debug("MINIO log storage service is not available, skipping artifact upload for jobId: {}", 
                    request.getJobId());
            return;
        }

        List<String> artifactPatterns = request.getArtifacts();
        if (artifactPatterns == null || artifactPatterns.isEmpty()) {
            logger.debug("No artifact patterns specified for jobId: {}", request.getJobId());
            return;
        }

        try {
            logger.info("Collecting artifacts for jobId: {} with patterns: {}", 
                    request.getJobId(), artifactPatterns);

            // Get working directory
            String workingDirectory = getWorkingDirectory(request);

            // Collect artifacts from container
            List<MinioLogStorageService.ArtifactFile> artifacts = 
                    artifactCollector.collectArtifacts(dockerClient, containerId, workingDirectory, artifactPatterns);

            if (artifacts.isEmpty()) {
                logger.info("No artifacts collected for jobId: {}", request.getJobId());
                return;
            }

            logger.info("Collected {} artifacts for jobId: {}", artifacts.size(), request.getJobId());

            // Upload artifacts to MINIO
            List<String> artifactUrls = minioLogStorageService.uploadArtifacts(request.getJobId(), artifacts);

            if (!artifactUrls.isEmpty()) {
                logger.info("Successfully uploaded {} artifacts to MINIO for jobId: {}", 
                        artifactUrls.size(), request.getJobId());
            } else {
                logger.warn("Failed to upload artifacts to MINIO for jobId: {} (non-fatal)", 
                        request.getJobId());
            }
        } catch (Exception e) {
            // Log error but don't throw exception - artifact upload failure shouldn't block job execution
            logger.error("Error collecting/uploading artifacts for jobId: {}: {} (non-fatal)", 
                    request.getJobId(), e.getMessage(), e);
        }
    }
}
