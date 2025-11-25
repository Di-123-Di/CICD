package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for artifact validation in PipelineValidator.
 */
class PipelineValidatorArtifactsTest {

    private PipelineValidator validator;
    private String testFilename = "test.yaml";

    @BeforeEach
    void setUp() {
        validator = new PipelineValidator(testFilename);
    }

    @Test
    void validate_withValidArtifacts_returnsValid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("build/app.jar", "build/reports/*.html")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isTrue();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void validate_withEmptyArtifactsList_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(new ArrayList<>());

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
        assertThat(result.getErrors().get(0).getMessage()).contains("empty `artifacts` list");
    }

    @Test
    void validate_withNullArtifactInList_returnsInvalid() {
        List<String> artifacts = new ArrayList<>();
        artifacts.add("build/app.jar");
        artifacts.add(null);
        PipelineConfiguration config = createConfigWithArtifacts(artifacts);

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
        assertThat(result.getErrors().get(0).getMessage()).contains("empty artifact specification");
    }

    @Test
    void validate_withEmptyStringArtifact_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("build/app.jar", "")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
        assertThat(result.getErrors().get(0).getMessage()).contains("empty artifact specification");
    }

    @Test
    void validate_withWhitespaceOnlyArtifact_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("build/app.jar", "   ")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
    }

    @Test
    void validate_withAbsolutePathArtifact_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("/build/app.jar")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
        assertThat(result.getErrors().get(0).getMessage()).contains("relative path");
    }

    @Test
    void validate_withInvalidPattern_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("build/***/doc/")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
    }

    @Test
    void validate_withInvalidCharacters_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("build/app@jar")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
    }

    @Test
    void validate_withValidPatterns_returnsValid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList(
                "README.md",
                "build/",
                "READ*",
                "*.java",
                "build/*/doc/",
                "build/**/doc/",
                "build/**/distribution"
            )
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validate_withoutArtifacts_returnsValid() {
        PipelineConfiguration config = createConfigWithoutArtifacts();

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validate_withMultipleJobsWithArtifacts_returnsValid() {
        Stage stage = new Stage("build", Arrays.asList(
            createJob("compile", Arrays.asList("build/app.jar")),
            createJob("test", Arrays.asList("build/reports/*.html"))
        ));

        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(Arrays.asList(stage));

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isTrue();
    }

    @Test
    void validate_withMixedValidAndInvalidArtifacts_returnsInvalid() {
        PipelineConfiguration config = createConfigWithArtifacts(
            Arrays.asList("build/app.jar", "/invalid/path")
        );

        ValidationResult<Void> result = validator.validate(config);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).isNotEmpty();
    }

    // Helper methods
    private PipelineConfiguration createConfigWithArtifacts(List<String> artifacts) {
        Job job = createJob("compile", artifacts);
        Stage stage = new Stage("build", Arrays.asList(job));
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(Arrays.asList(stage));
        return config;
    }

    private PipelineConfiguration createConfigWithoutArtifacts() {
        Job job = new Job("compile", "build", Arrays.asList("gradle build"));
        job.setImage("gradle:jdk21-corretto");
        Stage stage = new Stage("build", Arrays.asList(job));
        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(Arrays.asList(stage));
        return config;
    }

    private Job createJob(String name, List<String> artifacts) {
        Job job = new Job(name, "build", Arrays.asList("gradle build"));
        job.setImage("gradle:jdk21-corretto");
        if (artifacts != null) {
            job.setArtifacts(artifacts);
        }
        return job;
    }
}

