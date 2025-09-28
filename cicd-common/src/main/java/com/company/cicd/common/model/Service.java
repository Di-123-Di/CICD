package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a service configuration for a job.
 * Services are additional containers that run alongside the job.
 */
public class Service {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("alias")
    private String alias;
    
    @JsonProperty("image")
    private String image;
    
    @JsonProperty("command")
    private String command;
    
    @JsonProperty("variables")
    private Map<String, String> variables;
    
    @JsonProperty("ports")
    private String ports;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public Service() {
    }
    
    /**
     * Constructor for creating a service.
     *
     * @param name the name of the service
     * @param image the Docker image to use
     */
    public Service(String name, String image) {
        this.name = name;
        this.image = image;
    }
    
    /**
     * Gets the name of the service.
     *
     * @return the service name
     */
    public String getName() {
        return name;
    }
    
    /**
     * Sets the name of the service.
     *
     * @param name the service name
     */
    public void setName(String name) {
        this.name = name;
    }
    
    /**
     * Gets the alias for the service.
     *
     * @return the alias
     */
    public String getAlias() {
        return alias;
    }
    
    /**
     * Sets the alias for the service.
     *
     * @param alias the alias
     */
    public void setAlias(String alias) {
        this.alias = alias;
    }
    
    /**
     * Gets the Docker image for the service.
     *
     * @return the image name
     */
    public String getImage() {
        return image;
    }
    
    /**
     * Sets the Docker image for the service.
     *
     * @param image the image name
     */
    public void setImage(String image) {
        this.image = image;
    }
    
    /**
     * Gets the command to run in the service container.
     *
     * @return the command
     */
    public String getCommand() {
        return command;
    }
    
    /**
     * Sets the command to run in the service container.
     *
     * @param command the command
     */
    public void setCommand(String command) {
        this.command = command;
    }
    
    /**
     * Gets the environment variables for the service.
     *
     * @return the variables map
     */
    public Map<String, String> getVariables() {
        if (variables != null) {
            return new HashMap<>(variables);
        } else {
            return null;
        }
    }
    
    /**
     * Sets the environment variables for the service.
     *
     * @param variables the variables map
     */
    public void setVariables(Map<String, String> variables) {
        if (variables != null) {
            this.variables = new HashMap<>(variables);
        } else {
            this.variables = null;
        }
    }
    
    /**
     * Gets the port mapping for the service.
     *
     * @return the ports string
     */
    public String getPorts() {
        return ports;
    }
    
    /**
     * Sets the port mapping for the service.
     *
     * @param ports the ports string
     */
    public void setPorts(String ports) {
        this.ports = ports;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Service service = (Service) o;
        return Objects.equals(name, service.name) &&
               Objects.equals(alias, service.alias) &&
               Objects.equals(image, service.image) &&
               Objects.equals(command, service.command) &&
               Objects.equals(variables, service.variables) &&
               Objects.equals(ports, service.ports);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, alias, image, command, variables, ports);
    }
    
    @Override
    public String toString() {
        return "Service{" +
               "name='" + name + '\'' +
               ", alias='" + alias + '\'' +
               ", image='" + image + '\'' +
               ", command='" + command + '\'' +
               ", variables=" + variables +
               ", ports='" + ports + '\'' +
               '}';
    }
}
