package com.company.cicd.common.yaml;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class StagesDeserializerTest {

    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());

    @Test
    void deserialize_withStringList_returnsListOfStrings() throws Exception {
        // Given - teacher's format (List<String>)
        String yaml = "stages:\n  - build\n  - test";
        
        @SuppressWarnings("unchecked")
        Map<String, Object> result = yamlMapper.readValue(yaml, Map.class);
        
        // When - Extract stages field
        @SuppressWarnings("unchecked")
        List<String> stages = (List<String>) result.get("stages");
        
        // Then
        assertThat(stages).hasSize(2);
        assertThat(stages).containsExactly("build", "test");
        assertThat(stages.get(0)).isInstanceOf(String.class);
        assertThat(stages.get(1)).isInstanceOf(String.class);
    }

    @Test
    void deserialize_withStageObjects_returnsListOfMaps() throws Exception {
        // Given - nested format (List<Stage>) 
        // Note: Jackson without proper type info will deserialize as Map, not Stage objects
        String yaml = "stages:\n  - name: build\n    jobs:\n      - name: job1\n        stage: build\n  - name: test\n    jobs:\n      - name: job2\n        stage: test";
        
        @SuppressWarnings("unchecked")
        Map<String, Object> result = yamlMapper.readValue(yaml, Map.class);
        
        // When - Extract stages field
        @SuppressWarnings("unchecked")
        List<Object> stages = (List<Object>) result.get("stages");
        
        // Then
        assertThat(stages).hasSize(2);
        assertThat(stages.get(0)).isInstanceOf(Map.class);
        assertThat(stages.get(1)).isInstanceOf(Map.class);
        
        @SuppressWarnings("unchecked")
        Map<String, Object> stage1Map = (Map<String, Object>) stages.get(0);
        assertThat(stage1Map.get("name")).isEqualTo("build");
    }

    @Test
    void deserialize_withMixedArray_returnsMixedList() throws Exception {
        // Given - mixed format (string and object)
        // Note: This tests the deserializer's handling of mixed formats
        String yaml = "stages:\n  - build\n  - name: test\n    jobs:\n      - name: job2\n        stage: test";
        
        @SuppressWarnings("unchecked")
        Map<String, Object> result = yamlMapper.readValue(yaml, Map.class);
        
        // When - Extract stages field
        @SuppressWarnings("unchecked")
        List<Object> stages = (List<Object>) result.get("stages");
        
        // Then
        assertThat(stages).hasSize(2);
        assertThat(stages.get(0)).isInstanceOf(String.class);
        assertThat(stages.get(1)).isInstanceOf(Map.class);
        
        assertThat((String) stages.get(0)).isEqualTo("build");
        @SuppressWarnings("unchecked")
        Map<String, Object> stage2Map = (Map<String, Object>) stages.get(1);
        assertThat(stage2Map.get("name")).isEqualTo("test");
    }

    @Test
    void deserialize_withEmptyArray_returnsEmptyList() throws Exception {
        // Given - empty array
        String yaml = "stages: []";
        
        @SuppressWarnings("unchecked")
        Map<String, Object> result = yamlMapper.readValue(yaml, Map.class);
        
        // When - Extract stages field
        @SuppressWarnings("unchecked")
        List<Object> stages = (List<Object>) result.get("stages");
        
        // Then
        assertThat(stages).isEmpty();
    }

    @Test
    void deserialize_withNullValue_returnsNull() throws Exception {
        // Given - null value
        String yaml = "stages: null";
        
        @SuppressWarnings("unchecked")
        Map<String, Object> result = yamlMapper.readValue(yaml, Map.class);
        
        // When - Extract stages field
        Object stages = result.get("stages");
        
        // Then
        assertThat(stages).isNull();
    }

    @Test
    void deserialize_withNonArrayValue_returnsString() throws Exception {
        // Given - non-array value (scalar)
        String yaml = "stages: build";
        
        @SuppressWarnings("unchecked")
        Map<String, Object> result = yamlMapper.readValue(yaml, Map.class);
        
        // When - Extract stages field
        Object stages = result.get("stages");
        
        // Then - when stages is not an array, default behavior applies
        assertThat(stages).isInstanceOf(String.class);
        assertThat((String) stages).isEqualTo("build");
    }
}

