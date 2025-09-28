package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents the artifacts configuration for a job.
 * Artifacts are files that are created during job execution and can be used by other jobs.
 */
public class Artifacts {
    
    @JsonProperty("paths")
    private List<String> paths;
    
    @JsonProperty("exclude")
    private List<String> exclude;
    
    @JsonProperty("expire_in")
    private String expireIn;
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("untracked")
    private Boolean untracked;
    
    @JsonProperty("when")
    private String when;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public Artifacts() {
    }
    
    /**
     * Constructor for creating artifacts configuration.
     *
     * @param paths the list of file paths to include as artifacts
     */
    public Artifacts(List<String> paths) {
        if (paths != null) {
            this.paths = new ArrayList<>(paths);
        } else {
            this.paths = null;
        }
    }
    
    /**
     * Gets the list of file paths to include as artifacts.
     *
     * @return the paths list
     */
    public List<String> getPaths() {
        if (paths != null) {
            return new ArrayList<>(paths);
        } else {
            return null;
        }
    }
    
    /**
     * Sets the list of file paths to include as artifacts.
     *
     * @param paths the paths list
     */
    public void setPaths(List<String> paths) {
        if (paths != null) {
            this.paths = new ArrayList<>(paths);
        } else {
            this.paths = null;
        }
    }
    
    /**
     * Gets the list of file paths to exclude from artifacts.
     *
     * @return the exclude list
     */
    public List<String> getExclude() {
        if (exclude != null) {
            return new ArrayList<>(exclude);
        } else {
            return null;
        }
    }
    
    /**
     * Sets the list of file paths to exclude from artifacts.
     *
     * @param exclude the exclude list
     */
    public void setExclude(List<String> exclude) {
        if (exclude != null) {
            this.exclude = new ArrayList<>(exclude);
        } else {
            this.exclude = null;
        }
    }
    
    /**
     * Gets the expiration time for artifacts.
     *
     * @return the expire_in value
     */
    public String getExpireIn() {
        return expireIn;
    }
    
    /**
     * Sets the expiration time for artifacts.
     *
     * @param expireIn the expire_in value
     */
    public void setExpireIn(String expireIn) {
        this.expireIn = expireIn;
    }
    
    /**
     * Gets the name for the artifacts archive.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }
    
    /**
     * Sets the name for the artifacts archive.
     *
     * @param name the name
     */
    public void setName(String name) {
        this.name = name;
    }
    
    /**
     * Gets whether untracked files should be included in artifacts.
     *
     * @return true if untracked files should be included
     */
    public Boolean getUntracked() {
        return untracked;
    }
    
    /**
     * Sets whether untracked files should be included in artifacts.
     *
     * @param untracked true if untracked files should be included
     */
    public void setUntracked(Boolean untracked) {
        this.untracked = untracked;
    }
    
    /**
     * Gets the condition for when artifacts should be created.
     *
     * @return the when condition
     */
    public String getWhen() {
        return when;
    }
    
    /**
     * Sets the condition for when artifacts should be created.
     *
     * @param when the when condition
     */
    public void setWhen(String when) {
        this.when = when;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Artifacts artifacts = (Artifacts) o;
        return Objects.equals(paths, artifacts.paths) &&
               Objects.equals(exclude, artifacts.exclude) &&
               Objects.equals(expireIn, artifacts.expireIn) &&
               Objects.equals(name, artifacts.name) &&
               Objects.equals(untracked, artifacts.untracked) &&
               Objects.equals(when, artifacts.when);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(paths, exclude, expireIn, name, untracked, when);
    }
    
    @Override
    public String toString() {
        return "Artifacts{" +
               "paths=" + paths +
               ", exclude=" + exclude +
               ", expireIn='" + expireIn + '\'' +
               ", name='" + name + '\'' +
               ", untracked=" + untracked +
               ", when='" + when + '\'' +
               '}';
    }
}
