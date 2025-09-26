package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for YamlParser.
 * Tests YAML parsing functionality and error handling.
 */
class YamlParserTest {
    
    private YamlParser parser;
    
    @TempDir
    Path tempDir;
    
    @BeforeEach
    void setUp() {
        parser = new YamlParser();
    }
    
    @Test
    void parseFile_WithValidYaml_ShouldReturnSuccess() throws IOException {
        // Given
        String yamlContent = """
            stages:
              - name: build
                jobs:
                  - name: compile
                    stage: build
                    script:
                      - mvn compile
              - name: test
                jobs:
                  - name: unit-test
                    stage: test
                    script:
                      - mvn test
                    needs:
                      - compile
            """;
        
        Path yamlFile = tempDir.resolve("pipeline.yaml");
        Files.writeString(yamlFile, yamlContent);
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseFile(yamlFile.toString());
        
        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getStages()).hasSize(2);
        assertThat(result.getResult().getStages().get(0).getName()).isEqualTo("build");
        assertThat(result.getResult().getStages().get(1).getName()).isEqualTo("test");
    }
    
    @Test
    void parseFile_WithNonExistentFile_ShouldReturnError() {
        // Given
        String nonExistentFile = tempDir.resolve("nonexistent.yaml").toString();
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseFile(nonExistentFile);
        
        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getValidationResult().getErrorCount()).isEqualTo(1);
        assertThat(result.getValidationResult().getErrors().get(0).getMessage())
                .contains("File does not exist");
        assertThat(result.getValidationResult().getErrors().get(0).getErrorType())
                .isEqualTo(ErrorType.FILE_ERROR);
    }
    
    @Test
    void parseFile_WithInvalidYaml_ShouldReturnError() throws IOException {
        // Given
        String invalidYaml = """
            stages:
              - name: build
                jobs:
                  - name: compile
                    stage: build
                    script:
                      - mvn compile
                  invalid: yaml: content: [unclosed
            """;
        
        Path yamlFile = tempDir.resolve("invalid.yaml");
        Files.writeString(yamlFile, invalidYaml);
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseFile(yamlFile.toString());
        
        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getValidationResult().getErrorCount()).isEqualTo(1);
        assertThat(result.getValidationResult().getErrors().get(0).getMessage())
                .contains("Failed to parse YAML file");
        assertThat(result.getValidationResult().getErrors().get(0).getErrorType())
                .isEqualTo(ErrorType.PARSE_ERROR);
    }
    
    @Test
    void parseContent_WithValidYaml_ShouldReturnSuccess() {
        // Given
        String yamlContent = """
            stages:
              - name: build
                jobs:
                  - name: compile
                    stage: build
                    script:
                      - mvn compile
            """;
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseContent(yamlContent, "test.yaml");
        
        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getStages()).hasSize(1);
        assertThat(result.getResult().getStages().get(0).getName()).isEqualTo("build");
    }
    
    @Test
    void parseContent_WithInvalidYaml_ShouldReturnError() {
        // Given
        String invalidYaml = """
            stages:
              - name: build
                jobs:
                  - name: compile
                    stage: build
                    script:
                      - mvn compile
                  invalid: yaml: content: [unclosed
            """;
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseContent(invalidYaml, "test.yaml");
        
        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getValidationResult().getErrorCount()).isEqualTo(1);
        assertThat(result.getValidationResult().getErrors().get(0).getMessage())
                .contains("Failed to parse YAML content");
        assertThat(result.getValidationResult().getErrors().get(0).getErrorType())
                .isEqualTo(ErrorType.PARSE_ERROR);
    }
    
    @Test
    void parseFile_WithEmptyFile_ShouldReturnError() throws IOException {
        // Given
        Path emptyFile = tempDir.resolve("empty.yaml");
        Files.writeString(emptyFile, "");
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseFile(emptyFile.toString());
        
        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getValidationResult().getErrorCount()).isEqualTo(1);
        assertThat(result.getValidationResult().getErrors().get(0).getMessage())
                .contains("Failed to parse YAML file");
    }
    
    @Test
    void parseFile_WithComplexValidYaml_ShouldReturnSuccess() throws IOException {
        // Given
        String yamlContent = """
            stages:
              - name: build
                jobs:
                  - name: compile
                    stage: build
                    script:
                      - mvn compile
                    variables:
                      MAVEN_OPTS: -Xmx1024m
                  - name: package
                    stage: build
                    script:
                      - mvn package
                    needs:
                      - compile
                    artifacts:
                      paths:
                        - target/*.jar
                      expire_in: 1 week
              - name: test
                jobs:
                  - name: unit-test
                    stage: test
                    script:
                      - mvn test
                    needs:
                      - package
                    services:
                      - name: postgres
                        image: postgres:13
                        variables:
                          POSTGRES_DB: testdb
              - name: deploy
                jobs:
                  - name: deploy-staging
                    stage: deploy
                    script:
                      - mvn deploy
                    needs:
                      - unit-test
                    only:
                      - develop
            variables:
              MAVEN_OPTS: -Xmx512m
            """;
        
        Path yamlFile = tempDir.resolve("complex.yaml");
        Files.writeString(yamlFile, yamlContent);
        
        // When
        ParseResult<PipelineConfiguration> result = parser.parseFile(yamlFile.toString());
        
        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getStages()).hasSize(3);
        assertThat(result.getResult().getVariables()).containsEntry("MAVEN_OPTS", "-Xmx512m");
        
        // Check build stage
        var buildStage = result.getResult().getStages().get(0);
        assertThat(buildStage.getName()).isEqualTo("build");
        assertThat(buildStage.getJobs()).hasSize(2);
        
        // Check test stage
        var testStage = result.getResult().getStages().get(1);
        assertThat(testStage.getName()).isEqualTo("test");
        assertThat(testStage.getJobs()).hasSize(1);
        assertThat(testStage.getJobs().get(0).getServices()).hasSize(1);
        assertThat(testStage.getJobs().get(0).getServices().get(0).getName()).isEqualTo("postgres");
    }
}
