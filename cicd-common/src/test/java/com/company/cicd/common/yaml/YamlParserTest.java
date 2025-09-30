package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

public class YamlParserTest {

    @TempDir
    Path tmp;

    @Test
    void parse_validYaml_returnsResultValid() throws IOException {
        String yaml = "stages:\n  - name: build\n    jobs:\n      - name: j1\n";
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
}


