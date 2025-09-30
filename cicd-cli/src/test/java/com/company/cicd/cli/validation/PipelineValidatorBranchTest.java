package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class focused on improving branch coverage for PipelineValidator.
 * This class tests edge cases and conditional branches that are not covered by existing tests.
 */
public class PipelineValidatorBranchTest {

    private PipelineValidator validator;
    private String testFilename = "test.yaml";

    @BeforeEach
    void setUp() {
        validator = new PipelineValidator(testFilename);
    }

    @Test
    void testFindCyclePath_EmptyCycleVertices() throws Exception {
        // Test the branch where cycleVertices is empty
        Method findCyclePath = PipelineValidator.class.getDeclaredMethod(
            "findCyclePath", Graph.class, List.class);
        findCyclePath.setAccessible(true);

        Graph<String, DefaultEdge> graph = new DefaultDirectedGraph<>(DefaultEdge.class);
        List<String> emptyCycleVertices = new ArrayList<>();

        @SuppressWarnings("unchecked")
        List<String> result = (List<String>) findCyclePath.invoke(validator, graph, emptyCycleVertices);

        assertTrue(result.isEmpty());
    }

    @Test
    void testFindCyclePath_ComplexCycle() throws Exception {
        // Test complex cycle detection with multiple branches
        Method findCyclePath = PipelineValidator.class.getDeclaredMethod(
            "findCyclePath", Graph.class, List.class);
        findCyclePath.setAccessible(true);

        Graph<String, DefaultEdge> graph = new DefaultDirectedGraph<>(DefaultEdge.class);
        graph.addVertex("A");
        graph.addVertex("B");
        graph.addVertex("C");
        graph.addVertex("D");
        graph.addEdge("A", "B");
        graph.addEdge("B", "C");
        graph.addEdge("C", "D");
        graph.addEdge("D", "A"); // Creates A->B->C->D->A cycle

        List<String> cycleVertices = Arrays.asList("A", "B", "C", "D");

        @SuppressWarnings("unchecked")
        List<String> result = (List<String>) findCyclePath.invoke(validator, graph, cycleVertices);

        assertFalse(result.isEmpty());
        assertTrue(result.contains("A"));
    }

    @Test
    void testFindCyclePath_NoOutgoingEdges() throws Exception {
        // Test the branch where there are no outgoing edges
        Method findCyclePath = PipelineValidator.class.getDeclaredMethod(
            "findCyclePath", Graph.class, List.class);
        findCyclePath.setAccessible(true);

        Graph<String, DefaultEdge> graph = new DefaultDirectedGraph<>(DefaultEdge.class);
        graph.addVertex("A");
        graph.addVertex("B");
        // No edges added

        List<String> cycleVertices = Arrays.asList("A", "B");

        @SuppressWarnings("unchecked")
        List<String> result = (List<String>) findCyclePath.invoke(validator, graph, cycleVertices);

        assertFalse(result.isEmpty());
        assertEquals("A", result.get(0));
    }

    @Test
    void testFormatCycleMessage_EmptyPath() throws Exception {
        // Test the branch where cyclePath is empty
        Method formatCycleMessage = PipelineValidator.class.getDeclaredMethod(
            "formatCycleMessage", List.class);
        formatCycleMessage.setAccessible(true);

        List<String> emptyPath = new ArrayList<>();

        @SuppressWarnings("unchecked")
        String result = (String) formatCycleMessage.invoke(validator, emptyPath);

        assertEquals("cycle detected in `needs` requirements", result);
    }

    @Test
    void testFormatCycleMessage_SingleElement() throws Exception {
        // Test the branch where cyclePath has only one element
        Method formatCycleMessage = PipelineValidator.class.getDeclaredMethod(
            "formatCycleMessage", List.class);
        formatCycleMessage.setAccessible(true);

        List<String> singlePath = Arrays.asList("A");

        @SuppressWarnings("unchecked")
        String result = (String) formatCycleMessage.invoke(validator, singlePath);

        assertEquals("cycle detected in `needs` requirements. A", result);
    }

    @Test
    void testFormatCycleMessage_AlreadyCompleteCycle() throws Exception {
        // Test the branch where cyclePath already forms a complete cycle
        Method formatCycleMessage = PipelineValidator.class.getDeclaredMethod(
            "formatCycleMessage", List.class);
        formatCycleMessage.setAccessible(true);

        List<String> completeCycle = Arrays.asList("A", "B", "C", "A");

        @SuppressWarnings("unchecked")
        String result = (String) formatCycleMessage.invoke(validator, completeCycle);

        assertEquals("cycle detected in `needs` requirements. A -> B -> C -> A", result);
    }

    @Test
    void testFormatCycleMessage_IncompleteCycle() throws Exception {
        // Test the branch where cyclePath doesn't form a complete cycle
        Method formatCycleMessage = PipelineValidator.class.getDeclaredMethod(
            "formatCycleMessage", List.class);
        formatCycleMessage.setAccessible(true);

        List<String> incompleteCycle = Arrays.asList("A", "B", "C");

        @SuppressWarnings("unchecked")
        String result = (String) formatCycleMessage.invoke(validator, incompleteCycle);

        assertEquals("cycle detected in `needs` requirements. A -> B -> C -> A", result);
    }

    @Test
    void testIsNumeric_NullString() throws Exception {
        // Test the branch where string is null
        Method isNumeric = PipelineValidator.class.getDeclaredMethod("isNumeric", String.class);
        isNumeric.setAccessible(true);

        Boolean result = (Boolean) isNumeric.invoke(validator, (String) null);

        assertFalse(result);
    }

    @Test
    void testIsNumeric_EmptyString() throws Exception {
        // Test the branch where string is empty
        Method isNumeric = PipelineValidator.class.getDeclaredMethod("isNumeric", String.class);
        isNumeric.setAccessible(true);

        Boolean result = (Boolean) isNumeric.invoke(validator, "");

        assertFalse(result);
    }

    @Test
    void testIsNumeric_NonNumericString() throws Exception {
        // Test the branch where string is not numeric (NumberFormatException)
        Method isNumeric = PipelineValidator.class.getDeclaredMethod("isNumeric", String.class);
        isNumeric.setAccessible(true);

        Boolean result = (Boolean) isNumeric.invoke(validator, "abc");

        assertFalse(result);
    }

    @Test
    void testIsNumeric_ValidNumericString() throws Exception {
        // Test the branch where string is valid numeric
        Method isNumeric = PipelineValidator.class.getDeclaredMethod("isNumeric", String.class);
        isNumeric.setAccessible(true);

        Boolean result = (Boolean) isNumeric.invoke(validator, "123");

        assertTrue(result);
    }

    @Test
    void testGetAllStageNames() throws Exception {
        // Test the getAllStageNames method which has 0% coverage
        Method getAllStageNames = PipelineValidator.class.getDeclaredMethod(
            "getAllStageNames", PipelineConfiguration.class);
        getAllStageNames.setAccessible(true);

        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage1 = new Stage();
        stage1.setName("stage1");
        stages.add(stage1);
        
        Stage stage2 = new Stage();
        stage2.setName("stage2");
        stages.add(stage2);
        
        Stage nullStage = null;
        stages.add(nullStage);
        
        config.setStages(stages);

        @SuppressWarnings("unchecked")
        java.util.Set<String> result = (java.util.Set<String>) getAllStageNames.invoke(validator, config);

        assertEquals(2, result.size());
        assertTrue(result.contains("stage1"));
        assertTrue(result.contains("stage2"));
    }


    @Test
    void testGetAllJobNames_WithNullJobs() {
        // Test getAllJobNames with null jobs
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        stage.setJobs(null);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        assertFalse(result.isValid());
    }


    @Test
    void testValidateStages_WithEmptyStages() {
        // Test validateStages with empty stages list
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(new ArrayList<>());

        ValidationResult<Void> result = validator.validate(config);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
            .anyMatch(error -> error.getMessage().contains("At least 1 stage must be defined")));
    }

    @Test
    void testValidateStages_WithNullStageInList() {
        // Test validateStages with null stage in the list
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        stages.add(null);
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
            .anyMatch(error -> error.getMessage().contains("Stage at index 0 is null")));
    }

    @Test
    void testValidateJobs_WithNullJobInList() {
        // Test validateJobs with null job in the list
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        List<Job> jobs = new ArrayList<>();
        jobs.add(null);
        stage.setJobs(jobs);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
            .anyMatch(error -> error.getMessage().contains("Job at index 0 in stage `test-stage` is null")));
    }

    @Test
    void testValidateJobs_WithNullJobName() {
        // Test validateJobs with null job name
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        List<Job> jobs = new ArrayList<>();
        
        Job job = new Job();
        job.setName(null); // null name
        jobs.add(job);
        stage.setJobs(jobs);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        // Should not fail for null job names, just skip them
        assertTrue(result.isValid());
    }

    @Test
    void testValidateTypeMismatches_WithNullJobName() {
        // Test validateTypeMismatches with null job name
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        List<Job> jobs = new ArrayList<>();
        
        Job job = new Job();
        job.setName(null); // null name
        jobs.add(job);
        stage.setJobs(jobs);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        // Should not fail for null job names
        assertTrue(result.isValid());
    }

    @Test
    void testValidateTypeMismatches_WithNonNumericString() {
        // Test validateTypeMismatches with non-numeric string (should not be flagged)
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        List<Job> jobs = new ArrayList<>();
        
        Job job = new Job();
        job.setName("valid-job-name"); // valid string name
        jobs.add(job);
        stage.setJobs(jobs);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        assertTrue(result.isValid());
    }

    @Test
    void testValidateCircularDependencies_WithEmptyGraph() {
        // Test circular dependency detection with empty graph
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        List<Job> jobs = new ArrayList<>();
        
        Job job = new Job();
        job.setName("job1");
        job.setNeeds(new ArrayList<>()); // no dependencies
        jobs.add(job);
        stage.setJobs(jobs);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        assertTrue(result.isValid());
    }

    @Test
    void testValidateCircularDependencies_WithNullNeeds() {
        // Test circular dependency detection with null needs
        PipelineConfiguration config = new PipelineConfiguration();
        List<Stage> stages = new ArrayList<>();
        
        Stage stage = new Stage();
        stage.setName("test-stage");
        List<Job> jobs = new ArrayList<>();
        
        Job job = new Job();
        job.setName("job1");
        job.setNeeds(null); // null needs
        jobs.add(job);
        stage.setJobs(jobs);
        stages.add(stage);
        
        config.setStages(stages);

        ValidationResult<Void> result = validator.validate(config);

        assertTrue(result.isValid());
    }
}
