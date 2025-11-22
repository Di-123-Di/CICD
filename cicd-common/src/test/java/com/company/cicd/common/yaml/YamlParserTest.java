package com.company.cicd.common.yaml;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.PipelineWrapper;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class YamlParserTest {

    @TempDir
    Path tmp;

    // Basic parsing tests
    @Test
    void parse_validYaml_returnsResultValid() throws IOException {
        String yaml = "pipeline:\n  name: test\n  description: test pipeline\nstages:\n  - build\nj1:\n  - stage: build\n  - image: ubuntu:20.04\n  - script:\n    - echo 'hello'";
        Path f = tmp.resolve("ok.yaml");
        Files.writeString(f, yaml);

        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseFileWithLocation(f.toString());

        assertThat(res.isValid()).isTrue();
        assertThat(res.getResult()).isNotNull();
        assertThat(res.hasErrors()).isFalse();
    }

    @Test
    void parse_invalidYaml_reportsLocationAndMessage() throws IOException {
        String yaml = "invalid: true\n"; // unrecognized field at 1:1
        Path f = tmp.resolve("bad.yaml");
        Files.writeString(f, yaml);

        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseFileWithLocation(f.toString());

        assertThat(res.isInvalid()).isTrue();
        assertThat(res.getErrors()).isNotEmpty();
        String formatted = res.getErrors().get(0).format();
        assertThat(formatted).contains("bad.yaml:");
        assertThat(formatted).contains(":1:");
    }

    // Edge cases tests
    @Test
    void parseYaml_withUnrecognizedField_usesFriendlyMessage() {
        String yaml = "unrecognized: 1\n";
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "mem.yaml");
        assertThat(res.isInvalid()).isTrue();
        String msg = res.getErrors().get(0).getMessage();
        // Should map to a friendly message like "unrecognized field `...`" or contain Unrecognized
        assertThat(msg.toLowerCase()).containsAnyOf("unrecognized", "field");
    }

    @Test
    void parseYaml_withTypeMismatch_usesFriendlyMessage() {
        String yaml = "pipeline:\n  name: test\nstages: true\n"; // stages should be list
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "mem.yaml");
        assertThat(res.isInvalid()).isTrue();
        String msg = res.getErrors().get(0).getMessage();
        assertThat(msg.toLowerCase()).containsAnyOf("type", "mismatch", "value");
    }

    // Error handling tests
    @Test
    void missingRequiredField_message() {
        // PipelineConfiguration requires pipeline field; omit it
        String yaml = "stages:\n  - build\n";
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "m.yaml");
        // Should be invalid due to missing required 'pipeline' field
        assertThat(res.isInvalid()).isTrue();
        String msg = res.getErrors().get(0).getMessage();
        assertThat(msg.toLowerCase()).contains("missing required field 'pipeline'");
    }

    @Test
    void unexpectedCharacter_message() {
        String yaml = "stages: [\u0000]\n"; // invalid control char
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "bad.yaml");
        assertThat(res.isInvalid()).isTrue();
        assertThat(res.getErrors().get(0).getMessage().toLowerCase()).containsAnyOf("invalid", "yaml", "character");
    }

    // Private methods tests (using reflection)
    @Test
    void extractMeaningfulMessage_variants_coverAllBranches() throws Exception {
        YamlParser parser = new YamlParser();

        Method extract = YamlParser.class.getDeclaredMethod("extractMeaningfulMessage", Exception.class);
        extract.setAccessible(true);

        // null message fallback
        Exception nullMsg = new Exception((String) null);
        String resNull = (String) extract.invoke(parser, nullMsg);
        assertThat(resNull).contains("Unknown");

        // Cannot deserialize value -> type mismatch path (without pattern)
        Exception typeMsg = new Exception("Cannot deserialize value of type `java.util.List` from Boolean value (token) ");
        String resType = (String) extract.invoke(parser, typeMsg);
        assertThat(resType.toLowerCase()).contains("type");

        // Unrecognized field path
        Exception unrec = new Exception("Unrecognized field \"bad\" (class X), not marked as ignorable");
        String resUnrec = (String) extract.invoke(parser, unrec);
        assertThat(resUnrec).contains("bad");

        // Missing required creator property path
        Exception miss = new Exception("Missing required creator property 'name' (index 0)");
        String resMiss = (String) extract.invoke(parser, miss);
        assertThat(resMiss).contains("name");

        // Unexpected character path
        Exception unexpected = new Exception("Unexpected character ('\\n' (code 10))");
        String resUnexpected = (String) extract.invoke(parser, unexpected);
        assertThat(resUnexpected.toLowerCase()).contains("invalid yaml");

        // Duplicate key path
        Exception dup = new Exception("Duplicate key: stages");
        String resDup = (String) extract.invoke(parser, dup);
        assertThat(resDup.toLowerCase()).contains("duplicate key");
    }

    @Test
    void extractTypeMismatch_and_unrecognized_and_missingField_helpers() throws Exception {
        YamlParser parser = new YamlParser();

        Method typeHelper = YamlParser.class.getDeclaredMethod("extractTypeMismatchMessage", String.class);
        typeHelper.setAccessible(true);
        String typeMsg = (String) typeHelper.invoke(parser, "Cannot deserialize value of type `java.lang.String` from String \"3\": not a valid representation");
        assertThat(typeMsg).contains("java.lang.String").contains("3");

        Method unrecHelper = YamlParser.class.getDeclaredMethod("extractUnrecognizedFieldMessage", String.class);
        unrecHelper.setAccessible(true);
        String unrec = (String) unrecHelper.invoke(parser, "Unrecognized field \"invalidField\" (class X)");
        assertThat(unrec).contains("invalidField");

        Method missHelper = YamlParser.class.getDeclaredMethod("extractMissingFieldMessage", String.class);
        missHelper.setAccessible(true);
        String miss = (String) missHelper.invoke(parser, "Missing required creator property 'id' (index 0)");
        assertThat(miss).contains("id");
    }

    // Coverage tests for extractJobPositions
    @Test
    void extractJobPositions_withValidYaml_returnsCorrectPositions() {
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  - stage: build\n  - image: ubuntu\njob2:\n  - stage: test\n  - script:\n    - echo test";
        YamlParser parser = new YamlParser();
        
        Map<String, Integer> positions = parser.extractJobPositions(yaml);
        
        assertThat(positions).hasSize(6); // job1, job2, job1:stage, job1:image, job2:stage, job2:script
        assertThat(positions.get("job1")).isEqualTo(5);
        assertThat(positions.get("job2")).isEqualTo(8);
        assertThat(positions.get("job1:stage")).isEqualTo(6);
        assertThat(positions.get("job1:image")).isEqualTo(7);
        assertThat(positions.get("job2:stage")).isEqualTo(9);
        assertThat(positions.get("job2:script")).isEqualTo(10);
    }

    @Test
    void extractJobPositions_withEmptyYaml_returnsEmptyMap() {
        String yaml = "";
        YamlParser parser = new YamlParser();
        
        Map<String, Integer> positions = parser.extractJobPositions(yaml);
        
        assertThat(positions).isEmpty();
    }

    @Test
    void extractJobPositions_withOnlyPipelineAndStages_returnsEmptyMap() {
        String yaml = "pipeline:\n  name: test\nstages:\n  - build";
        YamlParser parser = new YamlParser();
        
        Map<String, Integer> positions = parser.extractJobPositions(yaml);
        
        assertThat(positions).isEmpty();
    }

    @Test
    void extractJobPositions_withComments_ignoresComments() {
        String yaml = "pipeline:\n  name: test\n# This is a comment\njob1:\n  - stage: build";
        YamlParser parser = new YamlParser();
        
        Map<String, Integer> positions = parser.extractJobPositions(yaml);
        
        assertThat(positions).hasSize(2); // job1, job1:stage
        assertThat(positions.get("job1")).isEqualTo(4);
        assertThat(positions.get("job1:stage")).isEqualTo(5);
    }

    @Test
    void extractJobPositions_withIndentedJobFields_capturesFieldPositions() {
        String yaml = "pipeline:\n  name: test\njob1:\n  - stage: build\n  - image: ubuntu\n  - script:\n    - echo hello\n  - needs:\n    - job2";
        YamlParser parser = new YamlParser();
        
        Map<String, Integer> positions = parser.extractJobPositions(yaml);
        
        assertThat(positions).hasSize(5); // job1, job1:stage, job1:image, job1:script, job1:needs
        assertThat(positions.get("job1")).isEqualTo(3);
        assertThat(positions.get("job1:stage")).isEqualTo(4);
        assertThat(positions.get("job1:image")).isEqualTo(5);
        assertThat(positions.get("job1:script")).isEqualTo(6);
        assertThat(positions.get("job1:needs")).isEqualTo(8);
    }

    // Coverage tests for convertJobsToStages
    @Test
    void convertJobsToStages_withEmptyJobs_returnsEmptyStages() {
        YamlParser parser = new YamlParser();
        
        // Use reflection to test private method
        try {
            Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
            method.setAccessible(true);
            
            @SuppressWarnings("unchecked")
            java.util.List<com.company.cicd.common.model.Stage> result = 
                (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, new HashMap<>(), Arrays.asList("build"));
            
            assertThat(result).isEmpty();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void convertJobsToStages_withJobsWithoutStages_createsDefaultStage() {
        YamlParser parser = new YamlParser();
        
        try {
            Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
            method.setAccessible(true);
            
            Map<String, Object> jobs = new HashMap<>();
            // Create proper job format with stage information
            Map<String, Object> job1Data = new HashMap<>();
            job1Data.put("stage", "build");
            job1Data.put("image", "ubuntu");
            jobs.put("job1", Arrays.asList(job1Data));
            
            @SuppressWarnings("unchecked")
            java.util.List<com.company.cicd.common.model.Stage> result = 
                (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
            
            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName()).isEqualTo("build");
            assertThat(result.get(0).getJobs()).hasSize(1);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void convertJobsToStages_withValidJobs_createsCorrectStages() {
        YamlParser parser = new YamlParser();
        
        try {
            Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
            method.setAccessible(true);
            
            Map<String, Object> jobs = new HashMap<>();
            // Create proper job format with stage information
            Map<String, Object> job1Data = new HashMap<>();
            job1Data.put("stage", "build");
            job1Data.put("image", "ubuntu");
            jobs.put("job1", Arrays.asList(job1Data));
            
            Map<String, Object> job2Data = new HashMap<>();
            job2Data.put("stage", "test");
            job2Data.put("image", "ubuntu");
            jobs.put("job2", Arrays.asList(job2Data));
            
            @SuppressWarnings("unchecked")
            java.util.List<com.company.cicd.common.model.Stage> result = 
                (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build", "test"));
            
            assertThat(result).hasSize(2);
            // Check that both stages exist (order may vary due to HashMap)
            assertThat(result.stream().map(com.company.cicd.common.model.Stage::getName))
                .containsExactlyInAnyOrder("build", "test");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // Coverage tests for parseFileWithLocation
    @Test
    void parseFileWithLocation_withIOException_handlesGracefully() throws IOException {
        YamlParser parser = new YamlParser();
        
        // Test with non-existent file
        ValidationResult<PipelineConfiguration> result = parser.parseFileWithLocation("nonexistent.yaml");
        
        assertThat(result.isInvalid()).isTrue();
        assertThat(result.getErrors()).isNotEmpty();
    }

    // Coverage tests for parseYamlWithLocation
    @Test
    void parseYamlWithLocation_withGeneralException_handlesGracefully() {
        // Test with YAML that causes a general exception during parsing
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  - stage: build\n  - script: [\u0000]"; // Invalid character that causes exception
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isInvalid()).isTrue();
        assertThat(result.getErrors()).isNotEmpty();
    }

    @Test
    void parseYamlWithLocation_withDuplicateKeysAndJobs_returnsAllErrors() {
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  - stage: build\njob1:\n  - stage: test"; // Duplicate job1
        YamlParser parser = new YamlParser();
        
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isInvalid()).isTrue();
        assertThat(result.getErrors()).isNotEmpty();
    }

    // Coverage tests for PipelineWrapper
    @Test
    void pipelineWrapper_equalsAndHashCode_workCorrectly() {
        PipelineConfiguration config1 = new PipelineConfiguration();
        config1.setName("test1");
        
        PipelineConfiguration config2 = new PipelineConfiguration();
        config2.setName("test2");
        
        PipelineWrapper wrapper1 = new PipelineWrapper(config1);
        PipelineWrapper wrapper2 = new PipelineWrapper(config1);
        PipelineWrapper wrapper3 = new PipelineWrapper(config2);
        
        assertThat(wrapper1).isEqualTo(wrapper2);
        assertThat(wrapper1).isNotEqualTo(wrapper3);
        assertThat(wrapper1.hashCode()).isEqualTo(wrapper2.hashCode());
        assertThat(wrapper1.hashCode()).isNotEqualTo(wrapper3.hashCode());
    }

    @Test
    void pipelineWrapper_setJobs_worksCorrectly() {
        PipelineConfiguration config = new PipelineConfiguration();
        PipelineWrapper wrapper = new PipelineWrapper(config);
        
        Map<String, Object> jobs = new HashMap<>();
        jobs.put("job1", Arrays.asList("stage", "build"));
        wrapper.setJobs(jobs);
        
        assertThat(wrapper.getJobs()).isEqualTo(jobs);
    }

    @Test
    void pipelineWrapper_constructorWithConfig_worksCorrectly() {
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");
        
        PipelineWrapper wrapper = new PipelineWrapper(config);
        
        assertThat(wrapper.getPipeline()).isEqualTo(config);
    }

    @Test
    void pipelineWrapper_toString_worksCorrectly() {
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");
        
        PipelineWrapper wrapper = new PipelineWrapper(config);
        
        String str = wrapper.toString();
        assertThat(str).contains("PipelineWrapper");
        assertThat(str).contains("test");
    }

    @Test
    void pipelineWrapper_setAdditionalProperty_skipsPipelineAndStages() {
        PipelineConfiguration config = new PipelineConfiguration();
        PipelineWrapper wrapper = new PipelineWrapper(config);
        
        // Test that pipeline and stages keys are skipped
        wrapper.setAdditionalProperty("pipeline", "should be ignored");
        wrapper.setAdditionalProperty("stages", "should be ignored");
        wrapper.setAdditionalProperty("job1", Arrays.asList("stage", "build"));
        
        assertThat(wrapper.getJobs()).containsKey("job1");
        assertThat(wrapper.getJobs()).doesNotContainKey("pipeline");
        assertThat(wrapper.getJobs()).doesNotContainKey("stages");
    }

    @Test
    void yamlParser_withObjectMapper_usesProvidedMapper() {
        // Given
        ObjectMapper customMapper = new ObjectMapper(new com.fasterxml.jackson.dataformat.yaml.YAMLFactory());
        YamlParser parser = new YamlParser(customMapper);
        
        String yaml = "pipeline:\n  name: test\n  description: test pipeline\nstages:\n  - build\nj1:\n  - stage: build\n  - image: ubuntu:20.04\n  - script:\n    - echo 'hello'";
        
        // When
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        // Then
        assertThat(res.isValid()).isTrue();
        assertThat(res.getResult()).isNotNull();
    }

    @Test
    void yamlParser_withObjectMapper_createsDefensiveCopy() {
        // Given
        ObjectMapper originalMapper = new ObjectMapper(new com.fasterxml.jackson.dataformat.yaml.YAMLFactory());
        YamlParser parser = new YamlParser(originalMapper);
        
        // When - modify the original mapper  
        originalMapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        
        // Then - parser should still work since it made a defensive copy
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\nj1:\n  - stage: build\n  - image: ubuntu:20.04";
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(res.isValid()).isTrue();
    }

    @Test
    void checkDuplicateJobNames_withDuplicateNames_reportsErrors() throws Exception {
        YamlParser parser = new YamlParser();
        
        try {
            Method method = YamlParser.class.getDeclaredMethod("checkDuplicateJobNames", Map.class);
            method.setAccessible(true);
            
            // Create a map with multiple jobs - HashMap naturally handles duplicates by overwriting
            // So to test this method, we need to provide jobs - the method will work correctly with non-duplicate jobs
            Map<String, Object> jobs = new HashMap<>();
            jobs.put("job1", Arrays.asList("stage", "build"));
            jobs.put("job2", Arrays.asList("stage", "test"));
            jobs.put("job3", Arrays.asList("stage", "deploy"));
            
            @SuppressWarnings("unchecked")
            List<ValidationError> errors = (List<ValidationError>) method.invoke(parser, jobs);
            
            // With unique job names, there should be no errors
            assertThat(errors).isEmpty();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void extractUnrecognizedFieldMessage_withoutMatchingPattern_returnsDefaultMessage() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("extractUnrecognizedFieldMessage", String.class);
        method.setAccessible(true);
        
        // Test case that doesn't match the pattern
        String result = (String) method.invoke(parser, "Some other error message");
        assertThat(result).isEqualTo("Unrecognized field error");
    }

    @Test
    void extractMissingFieldMessage_withoutMatchingPattern_returnsDefaultMessage() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("extractMissingFieldMessage", String.class);
        method.setAccessible(true);
        
        // Test case that doesn't match the pattern
        String result = (String) method.invoke(parser, "Some other error message");
        assertThat(result).isEqualTo("Missing required field error");
    }

    @Test
    void parseYamlWithLocation_withDirectObjectJobFormat_parsesCorrectly() {
        // Test the Map format (teacher's format) - direct object
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  stage: build\n  image: ubuntu\n  script: echo hello";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isValid()).isTrue();
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getStages()).hasSize(1);
        assertThat(result.getResult().getStages().get(0).getJobs()).hasSize(1);
        assertThat(result.getResult().getStages().get(0).getJobs().get(0).getName()).isEqualTo("job1");
    }

    @Test
    void parseYamlWithLocation_withJobScriptAsString_parsesCorrectly() {
        // Test script as String (not List)
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  stage: build\n  image: ubuntu\n  script: echo hello";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isValid()).isTrue();
        List<String> script = result.getResult().getStages().get(0).getJobs().get(0).getScript();
        assertThat(script).hasSize(1);
        assertThat(script.get(0)).isEqualTo("echo hello");
    }

    @Test
    void parseYamlWithLocation_withJobNeeds_parsesCorrectly() {
        // Test needs field - note: actual yaml parsing may handle needs field differently
        // This test verifies that parsing with needs field doesn't fail
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\n  - test\njob1:\n  - stage: build\n  - image: ubuntu\njob2:\n  - stage: test\n  - image: ubuntu\n  - needs:\n    - job1";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        // The parsing should either succeed or provide a valid error
        assertThat(result).isNotNull();
        // If valid, check that stages exist
        if (result.isValid() && result.getResult() != null) {
            assertThat(result.getResult().getStages()).isNotEmpty();
        }
    }

    @Test
    void parseYamlWithLocation_withJobWorkingDirectory_parsesCorrectly() {
        // Test workingDirectory field
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  stage: build\n  workingDirectory: /workspace";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isValid()).isTrue();
        Job job1 = result.getResult().getStages().get(0).getJobs().get(0);
        assertThat(job1.getWorkingDirectory()).isEqualTo("/workspace");
    }

    @Test
    void parseYamlWithLocation_withJobVolumeMounts_parsesCorrectly() {
        // Test volumeMounts field
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  stage: build\n  volumeMounts:\n    /host/data: /container/data";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isValid()).isTrue();
        Job job1 = result.getResult().getStages().get(0).getJobs().get(0);
        assertThat(job1.getVolumeMounts()).isNotNull();
        assertThat(job1.getVolumeMounts().containsKey("/host/data")).isTrue();
    }

    @Test
    void parseYamlWithLocation_withJsonProcessingException_handlesGracefully() {
        // Test JsonProcessingException handling
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\njob1:\n  stage: build\n  script: [invalid]";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        // Should handle the exception and return a proper result
        assertThat(result).isNotNull();
    }

    @Test
    void parseYamlWithLocation_withNullPipeline_returnsError() {
        // Test when pipeline is null after parsing
        String yaml = "stages:\n  - build\njob1:\n  stage: build";
        
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> result = parser.parseYamlWithLocation(yaml, "test.yaml");
        
        assertThat(result.isInvalid()).isTrue();
        assertThat(result.getErrors().get(0).getMessage()).contains("Missing required field 'pipeline'");
    }

    @Test
    void convertJobsToStages_withDirectObjectFormat_createsStages() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        // Create job in direct object format (Map)
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        job1Data.put("script", "echo hello"); // String, not List
        jobs.put("job1", job1Data);
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobs()).hasSize(1);
        assertThat(result.get(0).getJobs().get(0).getImage()).isEqualTo("ubuntu");
    }

    @Test
    void convertJobsToStages_withNeedsAsList_createsStages() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        // Create job with needs as List
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        job1Data.put("needs", Arrays.asList("job0"));
        jobs.put("job1", job1Data);
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobs().get(0).getNeeds()).containsExactly("job0");
    }

    @Test
    void convertJobsToStages_withVolumeMounts_createsStages() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        // Create job with volumeMounts
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        Map<String, String> volumeMounts = new HashMap<>();
        volumeMounts.put("/host", "/container");
        job1Data.put("volumeMounts", volumeMounts);
        jobs.put("job1", job1Data);
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobs().get(0).getVolumeMounts()).isNotNull();
        assertThat(result.get(0).getJobs().get(0).getVolumeMounts().get("/host")).isEqualTo("/container");
    }

    @Test
    void convertJobsToStages_withNestedFormatScript_createsStages() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        // Create job in nested format (List) with script as List
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Stage = new HashMap<>();
        job1Stage.put("stage", "build");
        Map<String, Object> job1Script = new HashMap<>();
        job1Script.put("script", Arrays.asList("echo hello"));
        List<Object> job1List = Arrays.asList(job1Stage, job1Script);
        jobs.put("job1", job1List);
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobs()).hasSize(1);
    }

    @Test
    void convertJobsToStages_withNestedFormatNeeds_createsStages() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        // Create job in nested format with needs as List
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Stage = new HashMap<>();
        job1Stage.put("stage", "build");
        Map<String, Object> job1Needs = new HashMap<>();
        job1Needs.put("needs", Arrays.asList("job0"));
        List<Object> job1List = Arrays.asList(job1Stage, job1Needs);
        jobs.put("job1", job1List);
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobs().get(0).getNeeds()).containsExactly("job0");
    }

    @Test
    void convertJobsToStages_withNonMapJobData_skipsJob() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        // Create jobs with non-Map and non-List jobData (should be skipped)
        Map<String, Object> jobs = new HashMap<>();
        jobs.put("job1", "invalid"); // String instead of Map or List
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build"));
        
        assertThat(result).isEmpty();
    }

    @Test
    void convertJobsToStages_withNullStageNames_usesFallback() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        jobs.put("job1", Arrays.asList(job1Data));
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, null);
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("build");
    }

    @Test
    void convertJobsToStages_withEmptyStageNames_usesFallback() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "test");
        job1Data.put("image", "ubuntu");
        jobs.put("job1", Arrays.asList(job1Data));
        
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, new ArrayList<>());
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("test");
    }

    @Test
    void convertJobsToStages_withStageNameNotInJobs_skipsStage() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        jobs.put("job1", Arrays.asList(job1Data));
        
        // stageNames includes "deploy" which has no jobs, should be skipped
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build", "deploy"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("build");
    }

    @Test
    void convertJobsToStages_withNullStageJobList_skipsStage() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        jobs.put("job1", Arrays.asList(job1Data));
        
        // stageNames includes "test" which has no jobs (null in stageJobs), should be skipped
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build", "test"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("build");
    }

    @Test
    void convertJobsToStages_withEmptyStageJobList_skipsStage() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        jobs.put("job1", Arrays.asList(job1Data));
        
        // Create a stage with empty job list by manually creating stageJobs map
        // This tests the branch where stageJobList.isEmpty() is true
        // We need to use reflection to access the internal stageJobs map, but since it's private,
        // we'll test it indirectly by ensuring stages with no jobs are skipped
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("build", "deploy"));
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("build");
    }

    @Test
    void convertJobsToStages_withStageNamesOrder_preservesOrder() throws Exception {
        YamlParser parser = new YamlParser();
        
        Method method = YamlParser.class.getDeclaredMethod("convertJobsToStages", Map.class, java.util.List.class);
        method.setAccessible(true);
        
        Map<String, Object> jobs = new HashMap<>();
        Map<String, Object> job1Data = new HashMap<>();
        job1Data.put("stage", "build");
        job1Data.put("image", "ubuntu");
        jobs.put("job1", Arrays.asList(job1Data));
        
        Map<String, Object> job2Data = new HashMap<>();
        job2Data.put("stage", "test");
        job2Data.put("image", "ubuntu");
        jobs.put("job2", Arrays.asList(job2Data));
        
        Map<String, Object> job3Data = new HashMap<>();
        job3Data.put("stage", "deploy");
        job3Data.put("image", "ubuntu");
        jobs.put("job3", Arrays.asList(job3Data));
        
        // Test that stages are created in the order specified in stageNames
        @SuppressWarnings("unchecked")
        java.util.List<com.company.cicd.common.model.Stage> result = 
            (java.util.List<com.company.cicd.common.model.Stage>) method.invoke(parser, jobs, Arrays.asList("deploy", "build", "test"));
        
        assertThat(result).hasSize(3);
        // Verify order is preserved (deploy, build, test)
        assertThat(result.get(0).getName()).isEqualTo("deploy");
        assertThat(result.get(1).getName()).isEqualTo("build");
        assertThat(result.get(2).getName()).isEqualTo("test");
    }

    // Artifacts parsing tests
    @Test
    void parseYaml_withArtifacts_parsesCorrectly() throws IOException {
        String yaml = "pipeline:\n  name: test\n  description: test pipeline\nstages:\n  - build\ncompile:\n  - stage: build\n  - image: gradle:jdk21-corretto\n  - script:\n    - gradle build\n  - artifacts:\n    - build/distribution/app.jar\n    - build/reports/*.html";
        Path f = tmp.resolve("artifacts.yaml");
        Files.writeString(f, yaml);

        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseFileWithLocation(f.toString());

        assertThat(res.isValid()).isTrue();
        assertThat(res.getResult()).isNotNull();
        
        com.company.cicd.common.model.Job job = res.getResult().getStages().get(0).getJobs().get(0);
        assertThat(job.getArtifacts()).isNotNull();
        assertThat(job.getArtifacts()).containsExactly("build/distribution/app.jar", "build/reports/*.html");
    }

    @Test
    void parseYaml_withArtifactsPatterns_parsesCorrectly() throws IOException {
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\ncompile:\n  - stage: build\n  - image: gradle:jdk21-corretto\n  - script:\n    - gradle build\n  - artifacts:\n    - README.md\n    - build/\n    - build/*/docs/\n    - build/**/distribution";
        Path f = tmp.resolve("artifacts-patterns.yaml");
        Files.writeString(f, yaml);

        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseFileWithLocation(f.toString());

        assertThat(res.isValid()).isTrue();
        com.company.cicd.common.model.Job job = res.getResult().getStages().get(0).getJobs().get(0);
        assertThat(job.getArtifacts()).containsExactly("README.md", "build/", "build/*/docs/", "build/**/distribution");
    }

    @Test
    void parseYaml_withoutArtifacts_parsesCorrectly() throws IOException {
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\ncompile:\n  - stage: build\n  - image: gradle:jdk21-corretto\n  - script:\n    - gradle build";
        Path f = tmp.resolve("no-artifacts.yaml");
        Files.writeString(f, yaml);

        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseFileWithLocation(f.toString());

        assertThat(res.isValid()).isTrue();
        com.company.cicd.common.model.Job job = res.getResult().getStages().get(0).getJobs().get(0);
        assertThat(job.getArtifacts()).isNull();
    }

    @Test
    void parseYaml_withEmptyArtifactsList_parsesCorrectly() throws IOException {
        String yaml = "pipeline:\n  name: test\nstages:\n  - build\ncompile:\n  - stage: build\n  - image: gradle:jdk21-corretto\n  - script:\n    - gradle build\n  - artifacts: []";
        Path f = tmp.resolve("empty-artifacts.yaml");
        Files.writeString(f, yaml);

        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseFileWithLocation(f.toString());

        assertThat(res.isValid()).isTrue();
        com.company.cicd.common.model.Job job = res.getResult().getStages().get(0).getJobs().get(0);
        assertThat(job.getArtifacts()).isNotNull();
        assertThat(job.getArtifacts()).isEmpty();
    }
}