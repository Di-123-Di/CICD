package com.company.cicd.jobexecutor.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for JobExecutionRequest getter methods to improve coverage.
 */
class JobExecutionRequestTest {

    private JobExecutionRequest jobExecutionRequest;

    @BeforeEach
    void setUp() {
        jobExecutionRequest = new JobExecutionRequest();
    }

    @Test
    void testGetNeeds_WithNullNeeds_ShouldReturnNull() {
        // Given
        jobExecutionRequest.setNeeds(null);

        // When
        List<String> result = jobExecutionRequest.getNeeds();

        // Then
        assertNull(result);
    }

    @Test
    void testGetNeeds_WithEmptyNeeds_ShouldReturnEmptyList() {
        // Given
        jobExecutionRequest.setNeeds(Arrays.asList());

        // When
        List<String> result = jobExecutionRequest.getNeeds();

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testGetNeeds_WithValidNeeds_ShouldReturnDefensiveCopy() {
        // Given
        List<String> originalNeeds = Arrays.asList("job-1", "job-2", "job-3");
        jobExecutionRequest.setNeeds(originalNeeds);

        // When
        List<String> result = jobExecutionRequest.getNeeds();

        // Then
        assertNotNull(result);
        assertEquals(3, result.size());
        assertEquals("job-1", result.get(0));
        assertEquals("job-2", result.get(1));
        assertEquals("job-3", result.get(2));
        
        // Verify it's a defensive copy
        assertNotSame(originalNeeds, result);
    }

    @Test
    void testGetNeeds_ModifyingReturnedList_ShouldNotAffectOriginal() {
        // Given
        List<String> originalNeeds = Arrays.asList("job-1", "job-2");
        jobExecutionRequest.setNeeds(originalNeeds);

        // When
        List<String> result = jobExecutionRequest.getNeeds();
        result.add("job-3");

        // Then
        List<String> originalAfterModification = jobExecutionRequest.getNeeds();
        assertEquals(2, originalAfterModification.size());
        assertEquals(3, result.size());
    }

    @Test
    void testGetEnvironmentVariables_WithNullEnvironment_ShouldReturnNull() {
        // Given
        jobExecutionRequest.setEnvironmentVariables(null);

        // When
        Map<String, String> result = jobExecutionRequest.getEnvironmentVariables();

        // Then
        assertNull(result);
    }

    @Test
    void testGetEnvironmentVariables_WithEmptyEnvironment_ShouldReturnEmptyMap() {
        // Given
        jobExecutionRequest.setEnvironmentVariables(new HashMap<>());

        // When
        Map<String, String> result = jobExecutionRequest.getEnvironmentVariables();

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testGetEnvironmentVariables_WithValidEnvironment_ShouldReturnDefensiveCopy() {
        // Given
        Map<String, String> originalEnv = new HashMap<>();
        originalEnv.put("VAR1", "value1");
        originalEnv.put("VAR2", "value2");
        jobExecutionRequest.setEnvironmentVariables(originalEnv);

        // When
        Map<String, String> result = jobExecutionRequest.getEnvironmentVariables();

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("value1", result.get("VAR1"));
        assertEquals("value2", result.get("VAR2"));
        
        // Verify it's a defensive copy
        assertNotSame(originalEnv, result);
    }

    @Test
    void testGetEnvironmentVariables_ModifyingReturnedMap_ShouldNotAffectOriginal() {
        // Given
        Map<String, String> originalEnv = new HashMap<>();
        originalEnv.put("VAR1", "value1");
        jobExecutionRequest.setEnvironmentVariables(originalEnv);

        // When
        Map<String, String> result = jobExecutionRequest.getEnvironmentVariables();
        result.put("VAR2", "value2");

        // Then
        Map<String, String> originalAfterModification = jobExecutionRequest.getEnvironmentVariables();
        assertEquals(1, originalAfterModification.size());
        assertEquals(2, result.size());
    }

    @Test
    void testGetVolumeMounts_WithNullVolumeMounts_ShouldReturnNull() {
        // Given
        jobExecutionRequest.setVolumeMounts(null);

        // When
        Map<String, String> result = jobExecutionRequest.getVolumeMounts();

        // Then
        assertNull(result);
    }

    @Test
    void testGetVolumeMounts_WithEmptyVolumeMounts_ShouldReturnEmptyMap() {
        // Given
        jobExecutionRequest.setVolumeMounts(new HashMap<>());

        // When
        Map<String, String> result = jobExecutionRequest.getVolumeMounts();

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testGetVolumeMounts_WithValidVolumeMounts_ShouldReturnDefensiveCopy() {
        // Given
        Map<String, String> originalVolumes = new HashMap<>();
        originalVolumes.put("/host/path1", "/container/path1");
        originalVolumes.put("/host/path2", "/container/path2");
        jobExecutionRequest.setVolumeMounts(originalVolumes);

        // When
        Map<String, String> result = jobExecutionRequest.getVolumeMounts();

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("/container/path1", result.get("/host/path1"));
        assertEquals("/container/path2", result.get("/host/path2"));
        
        // Verify it's a defensive copy
        assertNotSame(originalVolumes, result);
    }

    @Test
    void testGetVolumeMounts_ModifyingReturnedMap_ShouldNotAffectOriginal() {
        // Given
        Map<String, String> originalVolumes = new HashMap<>();
        originalVolumes.put("/host/path1", "/container/path1");
        jobExecutionRequest.setVolumeMounts(originalVolumes);

        // When
        Map<String, String> result = jobExecutionRequest.getVolumeMounts();
        result.put("/host/path2", "/container/path2");

        // Then
        Map<String, String> originalAfterModification = jobExecutionRequest.getVolumeMounts();
        assertEquals(1, originalAfterModification.size());
        assertEquals(2, result.size());
    }

    @Test
    void testSetNeeds_WithNullNeeds_ShouldSetToNull() {
        // When
        jobExecutionRequest.setNeeds(null);

        // Then
        assertNull(jobExecutionRequest.getNeeds());
    }

    @Test
    void testSetNeeds_WithValidNeeds_ShouldCreateDefensiveCopy() {
        // Given
        List<String> originalNeeds = Arrays.asList("job-1", "job-2");

        // When
        jobExecutionRequest.setNeeds(originalNeeds);

        // Then
        List<String> result = jobExecutionRequest.getNeeds();
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("job-1", result.get(0));
        assertEquals("job-2", result.get(1));
        
        // Verify it's a defensive copy
        assertNotSame(originalNeeds, result);
    }

    @Test
    void testSetNeeds_ModifyingOriginalList_ShouldNotAffectStoredList() {
        // Given
        List<String> originalNeeds = new ArrayList<>(Arrays.asList("job-1", "job-2"));
        jobExecutionRequest.setNeeds(originalNeeds);

        // When
        originalNeeds.add("job-3");

        // Then
        List<String> storedNeeds = jobExecutionRequest.getNeeds();
        assertEquals(2, storedNeeds.size());
        assertEquals(3, originalNeeds.size());
    }

    @Test
    void testSetEnvironmentVariables_WithNullEnvironment_ShouldSetToNull() {
        // When
        jobExecutionRequest.setEnvironmentVariables(null);

        // Then
        assertNull(jobExecutionRequest.getEnvironmentVariables());
    }

    @Test
    void testSetEnvironmentVariables_WithValidEnvironment_ShouldCreateDefensiveCopy() {
        // Given
        Map<String, String> originalEnv = new HashMap<>();
        originalEnv.put("VAR1", "value1");

        // When
        jobExecutionRequest.setEnvironmentVariables(originalEnv);

        // Then
        Map<String, String> result = jobExecutionRequest.getEnvironmentVariables();
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("value1", result.get("VAR1"));
        
        // Verify it's a defensive copy
        assertNotSame(originalEnv, result);
    }

    @Test
    void testSetEnvironmentVariables_ModifyingOriginalMap_ShouldNotAffectStoredMap() {
        // Given
        Map<String, String> originalEnv = new HashMap<>();
        originalEnv.put("VAR1", "value1");
        jobExecutionRequest.setEnvironmentVariables(originalEnv);

        // When
        originalEnv.put("VAR2", "value2");

        // Then
        Map<String, String> storedEnv = jobExecutionRequest.getEnvironmentVariables();
        assertEquals(1, storedEnv.size());
        assertEquals(2, originalEnv.size());
    }

    @Test
    void testSetVolumeMounts_WithNullVolumeMounts_ShouldSetToNull() {
        // When
        jobExecutionRequest.setVolumeMounts(null);

        // Then
        assertNull(jobExecutionRequest.getVolumeMounts());
    }

    @Test
    void testSetVolumeMounts_WithValidVolumeMounts_ShouldCreateDefensiveCopy() {
        // Given
        Map<String, String> originalVolumes = new HashMap<>();
        originalVolumes.put("/host/path1", "/container/path1");

        // When
        jobExecutionRequest.setVolumeMounts(originalVolumes);

        // Then
        Map<String, String> result = jobExecutionRequest.getVolumeMounts();
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("/container/path1", result.get("/host/path1"));
        
        // Verify it's a defensive copy
        assertNotSame(originalVolumes, result);
    }

    @Test
    void testSetVolumeMounts_ModifyingOriginalMap_ShouldNotAffectStoredMap() {
        // Given
        Map<String, String> originalVolumes = new HashMap<>();
        originalVolumes.put("/host/path1", "/container/path1");
        jobExecutionRequest.setVolumeMounts(originalVolumes);

        // When
        originalVolumes.put("/host/path2", "/container/path2");

        // Then
        Map<String, String> storedVolumes = jobExecutionRequest.getVolumeMounts();
        assertEquals(1, storedVolumes.size());
        assertEquals(2, originalVolumes.size());
    }

    @Test
    void testGetNeeds_WithSingleItem_ShouldReturnCorrectList() {
        // Given
        jobExecutionRequest.setNeeds(Arrays.asList("single-job"));

        // When
        List<String> result = jobExecutionRequest.getNeeds();

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("single-job", result.get(0));
    }

    @Test
    void testGetEnvironmentVariables_WithSingleItem_ShouldReturnCorrectMap() {
        // Given
        Map<String, String> env = new HashMap<>();
        env.put("SINGLE_VAR", "single_value");
        jobExecutionRequest.setEnvironmentVariables(env);

        // When
        Map<String, String> result = jobExecutionRequest.getEnvironmentVariables();

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("single_value", result.get("SINGLE_VAR"));
    }

    @Test
    void testGetVolumeMounts_WithSingleItem_ShouldReturnCorrectMap() {
        // Given
        Map<String, String> volumes = new HashMap<>();
        volumes.put("/single/host", "/single/container");
        jobExecutionRequest.setVolumeMounts(volumes);

        // When
        Map<String, String> result = jobExecutionRequest.getVolumeMounts();

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("/single/container", result.get("/single/host"));
    }
}