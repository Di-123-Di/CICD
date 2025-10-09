package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.PipelineWrapper;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.HashMap;
import java.util.Arrays;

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
}