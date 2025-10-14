package com.company.cicd.common.dto.common;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Configuration for Docker-based job execution.
 * Contains all necessary information to execute a job in a Docker container.
 */
public class DockerExecutionConfig {

    private static final long DEFAULT_TIMEOUT_SECONDS = 300; // 5 minutes default

    @JsonProperty("image")
    private String image;

    @JsonProperty("tag")
    private String tag = "latest";

    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("environment")
    private Map<String, String> environment;

    @JsonProperty("volumes")
    private List<VolumeMount> volumes;

    @JsonProperty("networkMode")
    private String networkMode = "bridge";

    @JsonProperty("memoryLimit")
    private String memoryLimit;

    @JsonProperty("cpuLimit")
    private String cpuLimit;

    @JsonProperty("timeout")
    private long timeout = DEFAULT_TIMEOUT_SECONDS;

    @JsonProperty("privileged")
    private boolean privileged = false;

    @JsonProperty("user")
    private String user;

    @JsonProperty("entrypoint")
    private List<String> entrypoint;

    @JsonProperty("command")
    private List<String> command;

    /**
     * Default constructor for Jackson deserialization.
     */
    public DockerExecutionConfig() {
        this.environment = new HashMap<>();
        this.volumes = new ArrayList<>();
        this.entrypoint = new ArrayList<>();
        this.command = new ArrayList<>();
    }

    /**
     * Constructor for creating a Docker execution config.
     *
     * @param image the Docker image name
     */
    public DockerExecutionConfig(String image) {
        this();
        this.image = image;
    }

    /**
     * Gets the Docker image name.
     *
     * @return the Docker image name
     */
    public String getImage() {
        return image;
    }

    /**
     * Sets the Docker image name.
     *
     * @param image the Docker image name
     */
    public void setImage(String image) {
        this.image = image;
    }

    /**
     * Gets the Docker image tag.
     *
     * @return the Docker image tag
     */
    public String getTag() {
        return tag;
    }

    /**
     * Sets the Docker image tag.
     *
     * @param tag the Docker image tag
     */
    public void setTag(String tag) {
        this.tag = tag;
    }

    /**
     * Gets the full image name with tag.
     *
     * @return the full image name
     */
    @JsonIgnore
    public String getFullImageName() {
        return image + ":" + tag;
    }

    /**
     * Gets the working directory.
     *
     * @return the working directory
     */
    public String getWorkingDirectory() {
        return workingDirectory;
    }

    /**
     * Sets the working directory.
     *
     * @param workingDirectory the working directory
     */
    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }

    /**
     * Gets the environment variables.
     *
     * @return the environment variables
     */
    public Map<String, String> getEnvironment() {
        return new HashMap<>(environment);
    }

    /**
     * Sets the environment variables.
     *
     * @param environment the environment variables
     */
    public void setEnvironment(Map<String, String> environment) {
        if (environment != null) {
            this.environment = new HashMap<>(environment);
        } else {
            this.environment = new HashMap<>();
        }
    }

    /**
     * Adds an environment variable.
     *
     * @param key   the environment variable key
     * @param value the environment variable value
     */
    public void addEnvironmentVariable(String key, String value) {
        this.environment.put(key, value);
    }

    /**
     * Gets the volume mounts.
     *
     * @return the volume mounts
     */
    public List<VolumeMount> getVolumes() {
        return new ArrayList<>(volumes);
    }

    /**
     * Sets the volume mounts.
     *
     * @param volumes the volume mounts
     */
    public void setVolumes(List<VolumeMount> volumes) {
        if (volumes != null) {
            this.volumes = new ArrayList<>(volumes);
        } else {
            this.volumes = new ArrayList<>();
        }
    }

    /**
     * Adds a volume mount.
     *
     * @param volume the volume mount to add
     */
    public void addVolume(VolumeMount volume) {
        if (volume != null) {
            this.volumes.add(volume);
        }
    }

    /**
     * Gets the network mode.
     *
     * @return the network mode
     */
    public String getNetworkMode() {
        return networkMode;
    }

    /**
     * Sets the network mode.
     *
     * @param networkMode the network mode
     */
    public void setNetworkMode(String networkMode) {
        this.networkMode = networkMode;
    }

    /**
     * Gets the memory limit.
     *
     * @return the memory limit
     */
    public String getMemoryLimit() {
        return memoryLimit;
    }

    /**
     * Sets the memory limit.
     *
     * @param memoryLimit the memory limit
     */
    public void setMemoryLimit(String memoryLimit) {
        this.memoryLimit = memoryLimit;
    }

    /**
     * Gets the CPU limit.
     *
     * @return the CPU limit
     */
    public String getCpuLimit() {
        return cpuLimit;
    }

    /**
     * Sets the CPU limit.
     *
     * @param cpuLimit the CPU limit
     */
    public void setCpuLimit(String cpuLimit) {
        this.cpuLimit = cpuLimit;
    }

    /**
     * Gets the timeout in seconds.
     *
     * @return the timeout in seconds
     */
    public long getTimeout() {
        return timeout;
    }

    /**
     * Sets the timeout in seconds.
     *
     * @param timeout the timeout in seconds
     */
    public void setTimeout(long timeout) {
        this.timeout = timeout;
    }

    /**
     * Checks if the container runs in privileged mode.
     *
     * @return true if privileged, false otherwise
     */
    public boolean isPrivileged() {
        return privileged;
    }

    /**
     * Sets the privileged mode.
     *
     * @param privileged the privileged mode
     */
    public void setPrivileged(boolean privileged) {
        this.privileged = privileged;
    }

    /**
     * Gets the user to run as.
     *
     * @return the user
     */
    public String getUser() {
        return user;
    }

    /**
     * Sets the user to run as.
     *
     * @param user the user
     */
    public void setUser(String user) {
        this.user = user;
    }

    /**
     * Gets the entrypoint.
     *
     * @return the entrypoint
     */
    public List<String> getEntrypoint() {
        return new ArrayList<>(entrypoint);
    }

    /**
     * Sets the entrypoint.
     *
     * @param entrypoint the entrypoint
     */
    public void setEntrypoint(List<String> entrypoint) {
        if (entrypoint != null) {
            this.entrypoint = new ArrayList<>(entrypoint);
        } else {
            this.entrypoint = new ArrayList<>();
        }
    }

    /**
     * Gets the command.
     *
     * @return the command
     */
    public List<String> getCommand() {
        return new ArrayList<>(command);
    }

    /**
     * Sets the command.
     *
     * @param command the command
     */
    public void setCommand(List<String> command) {
        if (command != null) {
            this.command = new ArrayList<>(command);
        } else {
            this.command = new ArrayList<>();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        DockerExecutionConfig that = (DockerExecutionConfig) o;
        return timeout == that.timeout &&
                privileged == that.privileged &&
                Objects.equals(image, that.image) &&
                Objects.equals(tag, that.tag) &&
                Objects.equals(workingDirectory, that.workingDirectory) &&
                Objects.equals(environment, that.environment) &&
                Objects.equals(volumes, that.volumes) &&
                Objects.equals(networkMode, that.networkMode) &&
                Objects.equals(memoryLimit, that.memoryLimit) &&
                Objects.equals(cpuLimit, that.cpuLimit) &&
                Objects.equals(user, that.user) &&
                Objects.equals(entrypoint, that.entrypoint) &&
                Objects.equals(command, that.command);
    }

    @Override
    public int hashCode() {
        return Objects.hash(image, tag, workingDirectory, environment, volumes, networkMode,
                memoryLimit, cpuLimit, timeout, privileged, user, entrypoint, command);
    }

    @Override
    public String toString() {
        return "DockerExecutionConfig{" +
                "image='" + image + '\'' +
                ", tag='" + tag + '\'' +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", environment=" + environment +
                ", volumes=" + volumes +
                ", networkMode='" + networkMode + '\'' +
                ", memoryLimit='" + memoryLimit + '\'' +
                ", cpuLimit='" + cpuLimit + '\'' +
                ", timeout=" + timeout +
                ", privileged=" + privileged +
                ", user='" + user + '\'' +
                ", entrypoint=" + entrypoint +
                ", command=" + command +
                '}';
    }

    /**
     * Represents a Docker volume mount.
     */
    public static class VolumeMount {

        @JsonProperty("hostPath")
        private String hostPath;

        @JsonProperty("containerPath")
        private String containerPath;

        @JsonProperty("mode")
        private String mode = "rw";

        /**
         * Default constructor for Jackson deserialization.
         */
        public VolumeMount() {
        }

        /**
         * Constructor for creating a volume mount.
         *
         * @param hostPath      the host path
         * @param containerPath the container path
         */
        public VolumeMount(String hostPath, String containerPath) {
            this.hostPath = hostPath;
            this.containerPath = containerPath;
        }

        /**
         * Gets the host path.
         *
         * @return the host path
         */
        public String getHostPath() {
            return hostPath;
        }

        /**
         * Sets the host path.
         *
         * @param hostPath the host path
         */
        public void setHostPath(String hostPath) {
            this.hostPath = hostPath;
        }

        /**
         * Gets the container path.
         *
         * @return the container path
         */
        public String getContainerPath() {
            return containerPath;
        }

        /**
         * Sets the container path.
         *
         * @param containerPath the container path
         */
        public void setContainerPath(String containerPath) {
            this.containerPath = containerPath;
        }

        /**
         * Gets the mount mode.
         *
         * @return the mount mode
         */
        public String getMode() {
            return mode;
        }

        /**
         * Sets the mount mode.
         *
         * @param mode the mount mode
         */
        public void setMode(String mode) {
            this.mode = mode;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            VolumeMount that = (VolumeMount) o;
            return Objects.equals(hostPath, that.hostPath) &&
                    Objects.equals(containerPath, that.containerPath) &&
                    Objects.equals(mode, that.mode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(hostPath, containerPath, mode);
        }

        @Override
        public String toString() {
            return "VolumeMount{" +
                    "hostPath='" + hostPath + '\'' +
                    ", containerPath='" + containerPath + '\'' +
                    ", mode='" + mode + '\'' +
                    '}';
        }
    }
}
