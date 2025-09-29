package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class YamlParserEdgeCasesTest {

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
        String yaml = "stages: true\n"; // stages should be list
        YamlParser parser = new YamlParser();
        ValidationResult<PipelineConfiguration> res = parser.parseYamlWithLocation(yaml, "mem.yaml");
        assertThat(res.isInvalid()).isTrue();
        String msg = res.getErrors().get(0).getMessage();
        assertThat(msg.toLowerCase()).containsAnyOf("type", "mismatch", "value");
    }
}


