package com.company.cicd.common.execution;

import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.model.ExecutionPlan;
import com.company.cicd.common.model.ExecutionStage;
import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Generates execution plans for pipeline configurations.
 * This class analyzes pipeline configurations and creates ordered execution plans.
 */
public class ExecutionPlanGenerator {
    
    /**
     * Generates an execution plan from a pipeline configuration.
     *
     * @param config the pipeline configuration
     * @return the execution plan
     * @throws IllegalArgumentException if the configuration is invalid
     */
    public ExecutionPlan generateExecutionPlan(PipelineConfiguration config) {
        if (config == null) {
            throw new IllegalArgumentException("Pipeline configuration cannot be null");
        }
        
        List<Stage> stages = config.getStages();
        if (stages == null || stages.isEmpty()) {
            throw new IllegalArgumentException("Pipeline must have at least one stage");
        }
        
        // Extract all jobs from the configuration
        List<Job> allJobs = extractAllJobs(stages);
        
        // Validate job dependencies
        validateJobDependencies(allJobs);
        
        // Check for circular dependencies
        detectCircularDependencies(allJobs);
        
        // Generate execution plan
        return buildExecutionPlan(stages, allJobs);
    }
    
    /**
     * Extracts all jobs from the pipeline stages.
     *
     * @param stages the list of stages
     * @return the list of all jobs
     */
    private List<Job> extractAllJobs(List<Stage> stages) {
        List<Job> allJobs = new ArrayList<>();
        
        for (Stage stage : stages) {
            if (stage.getJobs() != null) {
                allJobs.addAll(stage.getJobs());
            }
        }
        
        return allJobs;
    }
    
    /**
     * Validates that all job dependencies reference existing jobs.
     *
     * @param jobs the list of all jobs
     * @throws IllegalArgumentException if invalid dependencies are found
     */
    private void validateJobDependencies(List<Job> jobs) {
        Set<String> jobNames = jobs.stream()
                .map(Job::getName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        
        for (Job job : jobs) {
            if (job.getNeeds() != null) {
                for (String neededJob : job.getNeeds()) {
                    if (!jobNames.contains(neededJob)) {
                        throw new IllegalArgumentException(
                                "Job '" + job.getName() + "' depends on non-existent job '" + neededJob + "'");
                    }
                }
            }
        }
    }
    
    /**
     * Detects circular dependencies in job dependencies.
     *
     * @param jobs the list of all jobs
     * @throws IllegalArgumentException if circular dependencies are found
     */
    private void detectCircularDependencies(List<Job> jobs) {
        Map<String, List<String>> dependencyGraph = buildDependencyGraph(jobs);
        
        for (String jobName : dependencyGraph.keySet()) {
            Set<String> visited = new HashSet<>();
            Set<String> recursionStack = new HashSet<>();
            
            if (hasCircularDependency(jobName, dependencyGraph, visited, recursionStack)) {
                List<String> cycle = findCycle(jobName, dependencyGraph);
                throw new IllegalArgumentException(
                        "Circular dependency detected: " + String.join(" -> ", cycle));
            }
        }
    }
    
    /**
     * Builds a dependency graph from the jobs.
     *
     * @param jobs the list of jobs
     * @return the dependency graph
     */
    private Map<String, List<String>> buildDependencyGraph(List<Job> jobs) {
        Map<String, List<String>> graph = new HashMap<>();
        
        for (Job job : jobs) {
            String jobName = job.getName();
            if (jobName != null) {
                List<String> needs = job.getNeeds();
                if (needs != null) {
                    graph.put(jobName, new ArrayList<>(needs));
                } else {
                    graph.put(jobName, new ArrayList<>());
                }
            }
        }
        
        return graph;
    }
    
    /**
     * Checks if there's a circular dependency starting from a job.
     *
     * @param jobName the job name to check
     * @param graph the dependency graph
     * @param visited the set of visited jobs
     * @param recursionStack the current recursion stack
     * @return true if circular dependency is found
     */
    private boolean hasCircularDependency(String jobName, Map<String, List<String>> graph,
                                        Set<String> visited, Set<String> recursionStack) {
        if (recursionStack.contains(jobName)) {
            return true;
        }
        
        if (visited.contains(jobName)) {
            return false;
        }
        
        visited.add(jobName);
        recursionStack.add(jobName);
        
        List<String> dependencies = graph.get(jobName);
        if (dependencies != null) {
            for (String dependency : dependencies) {
                if (hasCircularDependency(dependency, graph, visited, recursionStack)) {
                    return true;
                }
            }
        }
        
        recursionStack.remove(jobName);
        return false;
    }
    
    /**
     * Finds the cycle in the dependency graph.
     *
     * @param startJob the starting job
     * @param graph the dependency graph
     * @return the cycle as a list of job names
     */
    private List<String> findCycle(String startJob, Map<String, List<String>> graph) {
        List<String> cycle = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        
        findCycleHelper(startJob, graph, visited, cycle);
        return cycle;
    }
    
    /**
     * Helper method to find the cycle.
     */
    private boolean findCycleHelper(String jobName, Map<String, List<String>> graph,
                                  Set<String> visited, List<String> cycle) {
        if (cycle.contains(jobName)) {
            // Found the cycle, remove everything before the start of the cycle
            int cycleStart = cycle.indexOf(jobName);
            cycle.subList(0, cycleStart).clear();
            cycle.add(jobName);
            return true;
        }
        
        if (visited.contains(jobName)) {
            return false;
        }
        
        visited.add(jobName);
        cycle.add(jobName);
        
        List<String> dependencies = graph.get(jobName);
        if (dependencies != null) {
            for (String dependency : dependencies) {
                if (findCycleHelper(dependency, graph, visited, cycle)) {
                    return true;
                }
            }
        }
        
        cycle.remove(cycle.size() - 1);
        return false;
    }
    
    /**
     * Builds the execution plan from stages and jobs.
     *
     * @param stages the list of stages
     * @param allJobs the list of all jobs
     * @return the execution plan
     */
    private ExecutionPlan buildExecutionPlan(List<Stage> stages, List<Job> allJobs) {
        ExecutionPlan plan = new ExecutionPlan();
        
        // Create a map of job name to job for quick lookup
        Map<String, Job> jobMap = allJobs.stream()
                .filter(job -> job.getName() != null)
                .collect(Collectors.toMap(Job::getName, job -> job));
        
        // Process each stage in order
        for (Stage stage : stages) {
            if (stage.getJobs() != null && !stage.getJobs().isEmpty()) {
                ExecutionStage executionStage = new ExecutionStage(stage.getName(), new ArrayList<>());
                
                // Sort jobs within the stage based on dependencies
                List<Job> sortedJobs = sortJobsByDependencies(stage.getJobs(), jobMap);
                
                // Convert jobs to execution jobs
                for (Job job : sortedJobs) {
                    ExecutionJob executionJob = new ExecutionJob(
                            job.getName(),
                            job.getImage(),
                            job.getScript(),
                            job.getNeeds()
                    );
                    executionStage.addJob(executionJob);
                }
                
                plan.addStage(executionStage);
            }
        }
        
        return plan;
    }
    
    /**
     * Sorts jobs within a stage based on their dependencies.
     *
     * @param jobs the list of jobs in the stage
     * @param jobMap the map of all jobs for dependency lookup
     * @return the sorted list of jobs
     */
    private List<Job> sortJobsByDependencies(List<Job> jobs, Map<String, Job> jobMap) {
        List<Job> sortedJobs = new ArrayList<>();
        Set<String> addedJobs = new HashSet<>();
        
        // Use topological sort to order jobs by dependencies
        while (sortedJobs.size() < jobs.size()) {
            boolean progress = false;
            
            for (Job job : jobs) {
                if (job.getName() != null && !addedJobs.contains(job.getName()) && canAddJob(job, addedJobs, jobMap)) {
                    sortedJobs.add(job);
                    addedJobs.add(job.getName());
                    progress = true;
                }
            }
            
            if (!progress) {
                // If we can't make progress, add remaining jobs in their original order
                for (Job job : jobs) {
                    if (job.getName() != null && !addedJobs.contains(job.getName())) {
                        sortedJobs.add(job);
                        addedJobs.add(job.getName());
                    }
                }
                break;
            }
        }
        
        return sortedJobs;
    }
    
    /**
     * Checks if a job can be added to the sorted list (all dependencies are satisfied).
     *
     * @param job the job to check
     * @param addedJobs the set of already added jobs
     * @param jobMap the map of all jobs
     * @return true if the job can be added
     */
    private boolean canAddJob(Job job, Set<String> addedJobs, Map<String, Job> jobMap) {
        if (job.getNeeds() == null || job.getNeeds().isEmpty()) {
            return true;
        }
        
        for (String neededJob : job.getNeeds()) {
            if (!addedJobs.contains(neededJob)) {
                return false;
            }
        }
        
        return true;
    }
}
