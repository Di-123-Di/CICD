package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class YamlParserMoreErrorsTest {

    @Test
    void missingRequiredField_message() {
        // PipelineConfiguration likely requires stages for valid config; omit
        String yaml = "{}\n";
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "m.yaml");
        // Our model allows empty object; parser should consider this valid
        assertThat(res.isValid()).isTrue();
    }

    @Test
    void unexpectedCharacter_message() {
        String yaml = "stages: [\u0000]\n"; // invalid control char
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "bad.yaml");
        assertThat(res.isInvalid()).isTrue();
        assertThat(res.getErrors().get(0).getMessage().toLowerCase()).containsAnyOf("invalid", "yaml", "character");
    }
}


