package com.company.cicd.common.yaml;

import com.company.cicd.common.model.Artifacts;
import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Service;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ErrorType;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.ParseResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    
    // ========== Job Class Tests ==========
    
    @Test
    void job_Constructor_ShouldInitializeFields() {
        // Given
        String name = "test-job";
        String stage = "test-stage";
        List<String> script = Arrays.asList("echo hello", "echo world");
        
        // When
        Job job = new Job(name, stage, script);
        
        // Then
        assertThat(job.getName()).isEqualTo(name);
        assertThat(job.getStage()).isEqualTo(stage);
        assertThat(job.getScript()).isEqualTo(script);
    }
    
    @Test
    void job_SettersAndGetters_ShouldWorkCorrectly() {
        // Given
        Job job = new Job("test", "build", Arrays.asList("mvn compile"));
        
        // When & Then - Test all setters and getters
        job.setWhen("on_success");
        assertThat(job.getWhen()).isEqualTo("on_success");
        
        job.setOnly(Arrays.asList("main", "develop"));
        assertThat(job.getOnly()).isEqualTo(Arrays.asList("main", "develop"));
        
        job.setExcept(Arrays.asList("feature/*"));
        assertThat(job.getExcept()).isEqualTo(Arrays.asList("feature/*"));
        
        Map<String, String> variables = new HashMap<>();
        variables.put("MAVEN_OPTS", "-Xmx1024m");
        job.setVariables(variables);
        assertThat(job.getVariables()).isEqualTo(variables);
        
        Artifacts artifacts = new Artifacts();
        artifacts.setPaths(Arrays.asList("target/*.jar"));
        job.setArtifacts(artifacts);
        assertThat(job.getArtifacts()).isEqualTo(artifacts);
        
        List<Service> services = Arrays.asList(new Service("postgres", "postgres:13"));
        job.setServices(services);
        assertThat(job.getServices()).isEqualTo(services);
        
        job.setImage("openjdk:11");
        assertThat(job.getImage()).isEqualTo("openjdk:11");
        
        job.setBeforeScript(Arrays.asList("apt-get update"));
        assertThat(job.getBeforeScript()).isEqualTo(Arrays.asList("apt-get update"));
        
        job.setAfterScript(Arrays.asList("cleanup.sh"));
        assertThat(job.getAfterScript()).isEqualTo(Arrays.asList("cleanup.sh"));
    }
    
    @Test
    void job_Equals_ShouldWorkCorrectly() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "build", Arrays.asList("mvn compile"));
        Job job3 = new Job("different", "build", Arrays.asList("mvn compile"));
        
        // When & Then
        assertThat(job1).isEqualTo(job2);
        assertThat(job1).isNotEqualTo(job3);
        assertThat(job1).isNotEqualTo(null);
        assertThat(job1).isNotEqualTo("not a job");
        
        // Test with different fields
        job1.setWhen("on_success");
        job2.setWhen("on_success");
        assertThat(job1).isEqualTo(job2);
        
        job1.setWhen("on_failure");
        assertThat(job1).isNotEqualTo(job2);
    }
    
    @Test
    void job_HashCode_ShouldWorkCorrectly() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "build", Arrays.asList("mvn compile"));
        Job job3 = new Job("different", "build", Arrays.asList("mvn compile"));
        
        // When & Then
        assertThat(job1.hashCode()).isEqualTo(job2.hashCode());
        assertThat(job1.hashCode()).isNotEqualTo(job3.hashCode());
        
        // Hash code should be consistent
        int hash1 = job1.hashCode();
        int hash2 = job1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void job_ToString_ShouldContainRelevantInformation() {
        // Given
        Job job = new Job("test-job", "build", Arrays.asList("mvn compile"));
        job.setWhen("on_success");
        job.setImage("openjdk:11");
        
        // When
        String toString = job.toString();
        
        // Then
        assertThat(toString).contains("test-job");
        assertThat(toString).contains("build");
        assertThat(toString).contains("mvn compile");
    }
    
    @Test
    void job_WithComplexConfiguration_ShouldWorkCorrectly() {
        // Given
        Job job = new Job("complex-job", "deploy", Arrays.asList("mvn deploy"));
        
        // When - Set all optional fields
        job.setWhen("on_success");
        job.setOnly(Arrays.asList("main", "develop"));
        job.setExcept(Arrays.asList("feature/*", "hotfix/*"));
        
        Map<String, String> variables = new HashMap<>();
        variables.put("MAVEN_OPTS", "-Xmx2048m");
        variables.put("JAVA_HOME", "/usr/lib/jvm/java-11");
        job.setVariables(variables);
        
        Artifacts artifacts = new Artifacts();
        artifacts.setPaths(Arrays.asList("target/*.jar", "target/*.war"));
        artifacts.setExclude(Arrays.asList("target/test-classes"));
        artifacts.setExpireIn("1 week");
        artifacts.setName("build-artifacts");
        job.setArtifacts(artifacts);
        
        List<Service> services = Arrays.asList(
            new Service("postgres", "postgres:13"),
            new Service("redis", "redis:6")
        );
        job.setServices(services);
        
        job.setImage("openjdk:11-jdk");
        job.setBeforeScript(Arrays.asList("apt-get update", "apt-get install -y curl"));
        job.setAfterScript(Arrays.asList("cleanup.sh", "notify.sh"));
        
        // Then - Verify all fields are set correctly
        assertThat(job.getName()).isEqualTo("complex-job");
        assertThat(job.getStage()).isEqualTo("deploy");
        assertThat(job.getScript()).isEqualTo(Arrays.asList("mvn deploy"));
        assertThat(job.getWhen()).isEqualTo("on_success");
        assertThat(job.getOnly()).isEqualTo(Arrays.asList("main", "develop"));
        assertThat(job.getExcept()).isEqualTo(Arrays.asList("feature/*", "hotfix/*"));
        assertThat(job.getVariables()).isEqualTo(variables);
        assertThat(job.getArtifacts()).isEqualTo(artifacts);
        assertThat(job.getServices()).isEqualTo(services);
        assertThat(job.getImage()).isEqualTo("openjdk:11-jdk");
        assertThat(job.getBeforeScript()).isEqualTo(Arrays.asList("apt-get update", "apt-get install -y curl"));
        assertThat(job.getAfterScript()).isEqualTo(Arrays.asList("cleanup.sh", "notify.sh"));
    }
    
    @Test
    void job_WithNullValues_ShouldHandleGracefully() {
        // Given
        Job job = new Job("test", "build", null);
        
        // When & Then - Test that null values are handled
        assertThat(job.getScript()).isNull();
        
        job.setWhen(null);
        assertThat(job.getWhen()).isNull();
        
        job.setOnly(null);
        assertThat(job.getOnly()).isNull();
        
        job.setExcept(null);
        assertThat(job.getExcept()).isNull();
        
        job.setVariables(null);
        assertThat(job.getVariables()).isNull();
        
        job.setArtifacts(null);
        assertThat(job.getArtifacts()).isNull();
        
        job.setServices(null);
        assertThat(job.getServices()).isNull();
        
        job.setImage(null);
        assertThat(job.getImage()).isNull();
        
        job.setBeforeScript(null);
        assertThat(job.getBeforeScript()).isNull();
        
        job.setAfterScript(null);
        assertThat(job.getAfterScript()).isNull();
    }
    
    @Test
    void job_EqualsWithDifferentFieldValues_ShouldReturnFalse() {
        // Given
        Job job1 = new Job("test", "build", Arrays.asList("mvn compile"));
        Job job2 = new Job("test", "build", Arrays.asList("mvn compile"));
        
        // When & Then - Test different field values
        job1.setWhen("on_success");
        job2.setWhen("on_failure");
        assertThat(job1).isNotEqualTo(job2);
        
        job2.setWhen("on_success");
        job1.setOnly(Arrays.asList("main"));
        job2.setOnly(Arrays.asList("develop"));
        assertThat(job1).isNotEqualTo(job2);
        
        job2.setOnly(Arrays.asList("main"));
        job1.setExcept(Arrays.asList("feature/*"));
        job2.setExcept(Arrays.asList("hotfix/*"));
        assertThat(job1).isNotEqualTo(job2);
        
        job2.setExcept(Arrays.asList("feature/*"));
        Map<String, String> vars1 = new HashMap<>();
        vars1.put("KEY1", "value1");
        Map<String, String> vars2 = new HashMap<>();
        vars2.put("KEY2", "value2");
        job1.setVariables(vars1);
        job2.setVariables(vars2);
        assertThat(job1).isNotEqualTo(job2);
    }
    
    // ========== Artifacts Class Tests ==========
    
    @Test
    void artifacts_Constructor_ShouldInitializeFields() {
        // Given
        List<String> paths = Arrays.asList("target/*.jar", "target/*.war");
        
        // When
        Artifacts artifacts = new Artifacts(paths);
        
        // Then
        assertThat(artifacts.getPaths()).isEqualTo(paths);
    }
    
    @Test
    void artifacts_SettersAndGetters_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When & Then - Test all setters and getters
        List<String> exclude = Arrays.asList("target/test-classes");
        artifacts.setExclude(exclude);
        assertThat(artifacts.getExclude()).isEqualTo(exclude);
        
        String expireIn = "1 week";
        artifacts.setExpireIn(expireIn);
        assertThat(artifacts.getExpireIn()).isEqualTo(expireIn);
        
        String name = "build-artifacts";
        artifacts.setName(name);
        assertThat(artifacts.getName()).isEqualTo(name);
        
        Boolean untracked = true;
        artifacts.setUntracked(untracked);
        assertThat(artifacts.getUntracked()).isEqualTo(untracked);
        
        String when = "on_success";
        artifacts.setWhen(when);
        assertThat(artifacts.getWhen()).isEqualTo(when);
    }
    
    @Test
    void artifacts_Equals_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts1 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts2 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts3 = new Artifacts(Arrays.asList("target/*.war"));
        
        // When & Then
        assertThat(artifacts1).isEqualTo(artifacts2);
        assertThat(artifacts1).isNotEqualTo(artifacts3);
        assertThat(artifacts1).isNotEqualTo(null);
        assertThat(artifacts1).isNotEqualTo("not an artifacts");
        
        // Test with different fields
        artifacts1.setExclude(Arrays.asList("test"));
        artifacts2.setExclude(Arrays.asList("test"));
        assertThat(artifacts1).isEqualTo(artifacts2);
        
        artifacts1.setExclude(Arrays.asList("different"));
        assertThat(artifacts1).isNotEqualTo(artifacts2);
    }
    
    @Test
    void artifacts_HashCode_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts1 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts2 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts3 = new Artifacts(Arrays.asList("target/*.war"));
        
        // When & Then
        assertThat(artifacts1.hashCode()).isEqualTo(artifacts2.hashCode());
        assertThat(artifacts1.hashCode()).isNotEqualTo(artifacts3.hashCode());
        
        // Hash code should be consistent
        int hash1 = artifacts1.hashCode();
        int hash2 = artifacts1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void artifacts_ToString_ShouldContainRelevantInformation() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        artifacts.setName("test-artifacts");
        artifacts.setExpireIn("1 week");
        
        // When
        String toString = artifacts.toString();
        
        // Then
        assertThat(toString).contains("target/*.jar");
        assertThat(toString).contains("test-artifacts");
    }
    
    @Test
    void artifacts_WithComplexConfiguration_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar", "target/*.war", "dist/*"));
        
        // When - Set all optional fields
        artifacts.setExclude(Arrays.asList("target/test-classes", "target/site"));
        artifacts.setExpireIn("2 weeks");
        artifacts.setName("production-artifacts");
        artifacts.setUntracked(false);
        artifacts.setWhen("on_success");
        
        // Then - Verify all fields are set correctly
        assertThat(artifacts.getPaths()).isEqualTo(Arrays.asList("target/*.jar", "target/*.war", "dist/*"));
        assertThat(artifacts.getExclude()).isEqualTo(Arrays.asList("target/test-classes", "target/site"));
        assertThat(artifacts.getExpireIn()).isEqualTo("2 weeks");
        assertThat(artifacts.getName()).isEqualTo("production-artifacts");
        assertThat(artifacts.getUntracked()).isEqualTo(false);
        assertThat(artifacts.getWhen()).isEqualTo("on_success");
    }
    
    @Test
    void artifacts_WithNullValues_ShouldHandleGracefully() {
        // Given
        Artifacts artifacts = new Artifacts(null);
        
        // When & Then - Test that null values are handled
        assertThat(artifacts.getPaths()).isNull();
        
        artifacts.setExclude(null);
        assertThat(artifacts.getExclude()).isNull();
        
        artifacts.setExpireIn(null);
        assertThat(artifacts.getExpireIn()).isNull();
        
        artifacts.setName(null);
        assertThat(artifacts.getName()).isNull();
        
        artifacts.setUntracked(null);
        assertThat(artifacts.getUntracked()).isNull();
        
        artifacts.setWhen(null);
        assertThat(artifacts.getWhen()).isNull();
    }
    
    @Test
    void artifacts_EqualsWithDifferentFieldValues_ShouldReturnFalse() {
        // Given
        Artifacts artifacts1 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts2 = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When & Then - Test different field values
        artifacts1.setExclude(Arrays.asList("test1"));
        artifacts2.setExclude(Arrays.asList("test2"));
        assertThat(artifacts1).isNotEqualTo(artifacts2);
        
        artifacts2.setExclude(Arrays.asList("test1"));
        artifacts1.setExpireIn("1 week");
        artifacts2.setExpireIn("2 weeks");
        assertThat(artifacts1).isNotEqualTo(artifacts2);
        
        artifacts2.setExpireIn("1 week");
        artifacts1.setName("name1");
        artifacts2.setName("name2");
        assertThat(artifacts1).isNotEqualTo(artifacts2);
        
        artifacts2.setName("name1");
        artifacts1.setUntracked(true);
        artifacts2.setUntracked(false);
        assertThat(artifacts1).isNotEqualTo(artifacts2);
        
        artifacts2.setUntracked(true);
        artifacts1.setWhen("on_success");
        artifacts2.setWhen("on_failure");
        assertThat(artifacts1).isNotEqualTo(artifacts2);
    }
    
    @Test
    void artifacts_WithEmptyLists_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList());
        
        // When
        artifacts.setExclude(Arrays.asList());
        
        // Then
        assertThat(artifacts.getPaths()).isEmpty();
        assertThat(artifacts.getExclude()).isEmpty();
    }
    
    // ========== Stage Class Tests ==========
    
    @Test
    void stage_Constructor_ShouldInitializeFields() {
        // Given
        String name = "test-stage";
        List<Job> jobs = Arrays.asList(new Job("job1", "test-stage", Arrays.asList("echo test")));
        
        // When
        Stage stage = new Stage(name, jobs);
        
        // Then
        assertThat(stage.getName()).isEqualTo(name);
        assertThat(stage.getJobs()).isEqualTo(jobs);
    }
    
    @Test
    void stage_SettersAndGetters_ShouldWorkCorrectly() {
        // Given
        Stage stage = new Stage("test", Arrays.asList());
        
        // When & Then - Test all setters and getters
        stage.setWhen("on_success");
        assertThat(stage.getWhen()).isEqualTo("on_success");
        
        stage.setOnly(Arrays.asList("main", "develop"));
        assertThat(stage.getOnly()).isEqualTo(Arrays.asList("main", "develop"));
        
        stage.setExcept(Arrays.asList("feature/*"));
        assertThat(stage.getExcept()).isEqualTo(Arrays.asList("feature/*"));
    }
    
    @Test
    void stage_IsEmpty_ShouldWorkCorrectly() {
        // Given
        Stage emptyStage = new Stage("empty", Arrays.asList());
        Stage nonEmptyStage = new Stage("non-empty", Arrays.asList(new Job("job1", "non-empty", Arrays.asList("echo test"))));
        
        // When & Then
        assertThat(emptyStage.isEmpty()).isTrue();
        assertThat(nonEmptyStage.isEmpty()).isFalse();
        
        // Test with null jobs
        Stage nullJobsStage = new Stage("null-jobs", null);
        assertThat(nullJobsStage.isEmpty()).isTrue();
    }
    
    @Test
    void stage_Equals_ShouldWorkCorrectly() {
        // Given
        Stage stage1 = new Stage("test", Arrays.asList());
        Stage stage2 = new Stage("test", Arrays.asList());
        Stage stage3 = new Stage("different", Arrays.asList());
        
        // When & Then
        assertThat(stage1).isEqualTo(stage2);
        assertThat(stage1).isNotEqualTo(stage3);
        assertThat(stage1).isNotEqualTo(null);
        assertThat(stage1).isNotEqualTo("not a stage");
        
        // Test with different fields
        stage1.setWhen("on_success");
        stage2.setWhen("on_success");
        assertThat(stage1).isEqualTo(stage2);
        
        stage1.setWhen("on_failure");
        assertThat(stage1).isNotEqualTo(stage2);
    }
    
    @Test
    void stage_HashCode_ShouldWorkCorrectly() {
        // Given
        Stage stage1 = new Stage("test", Arrays.asList());
        Stage stage2 = new Stage("test", Arrays.asList());
        Stage stage3 = new Stage("different", Arrays.asList());
        
        // When & Then
        assertThat(stage1.hashCode()).isEqualTo(stage2.hashCode());
        assertThat(stage1.hashCode()).isNotEqualTo(stage3.hashCode());
        
        // Hash code should be consistent
        int hash1 = stage1.hashCode();
        int hash2 = stage1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void stage_ToString_ShouldContainRelevantInformation() {
        // Given
        Stage stage = new Stage("test-stage", Arrays.asList());
        stage.setWhen("on_success");
        
        // When
        String toString = stage.toString();
        
        // Then
        assertThat(toString).contains("test-stage");
    }
    
    // ========== Service Class Tests ==========
    
    @Test
    void service_Constructor_ShouldInitializeFields() {
        // Given
        String name = "postgres";
        String image = "postgres:13";
        
        // When
        Service service = new Service(name, image);
        
        // Then
        assertThat(service.getName()).isEqualTo(name);
        assertThat(service.getImage()).isEqualTo(image);
    }
    
    @Test
    void service_SettersAndGetters_ShouldWorkCorrectly() {
        // Given
        Service service = new Service("postgres", "postgres:13");
        
        // When & Then - Test all setters and getters
        service.setAlias("db");
        assertThat(service.getAlias()).isEqualTo("db");
        
        service.setCommand("postgres -c 'max_connections=200'");
        assertThat(service.getCommand()).isEqualTo("postgres -c 'max_connections=200'");
        
        Map<String, String> variables = new HashMap<>();
        variables.put("POSTGRES_DB", "testdb");
        service.setVariables(variables);
        assertThat(service.getVariables()).isEqualTo(variables);
        
        service.setPorts("5432:5432");
        assertThat(service.getPorts()).isEqualTo("5432:5432");
    }
    
    @Test
    void service_Equals_ShouldWorkCorrectly() {
        // Given
        Service service1 = new Service("postgres", "postgres:13");
        Service service2 = new Service("postgres", "postgres:13");
        Service service3 = new Service("mysql", "mysql:8");
        
        // When & Then
        assertThat(service1).isEqualTo(service2);
        assertThat(service1).isNotEqualTo(service3);
        assertThat(service1).isNotEqualTo(null);
        assertThat(service1).isNotEqualTo("not a service");
        
        // Test with different fields
        service1.setAlias("db1");
        service2.setAlias("db1");
        assertThat(service1).isEqualTo(service2);
        
        service1.setAlias("db2");
        assertThat(service1).isNotEqualTo(service2);
    }
    
    @Test
    void service_HashCode_ShouldWorkCorrectly() {
        // Given
        Service service1 = new Service("postgres", "postgres:13");
        Service service2 = new Service("postgres", "postgres:13");
        Service service3 = new Service("mysql", "mysql:8");
        
        // When & Then
        assertThat(service1.hashCode()).isEqualTo(service2.hashCode());
        assertThat(service1.hashCode()).isNotEqualTo(service3.hashCode());
        
        // Hash code should be consistent
        int hash1 = service1.hashCode();
        int hash2 = service1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void service_ToString_ShouldContainRelevantInformation() {
        // Given
        Service service = new Service("postgres", "postgres:13");
        service.setAlias("db");
        
        // When
        String toString = service.toString();
        
        // Then
        assertThat(toString).contains("postgres");
        assertThat(toString).contains("postgres:13");
    }
    
    @Test
    void service_WithComplexConfiguration_ShouldWorkCorrectly() {
        // Given
        Service service = new Service("postgres", "postgres:13");
        
        // When - Set all optional fields
        service.setAlias("database");
        service.setCommand("postgres -c 'max_connections=200' -c 'shared_buffers=256MB'");
        
        Map<String, String> variables = new HashMap<>();
        variables.put("POSTGRES_DB", "testdb");
        variables.put("POSTGRES_USER", "testuser");
        variables.put("POSTGRES_PASSWORD", "testpass");
        service.setVariables(variables);
        
        service.setPorts("5432:5432");
        
        // Then - Verify all fields are set correctly
        assertThat(service.getName()).isEqualTo("postgres");
        assertThat(service.getImage()).isEqualTo("postgres:13");
        assertThat(service.getAlias()).isEqualTo("database");
        assertThat(service.getCommand()).isEqualTo("postgres -c 'max_connections=200' -c 'shared_buffers=256MB'");
        assertThat(service.getVariables()).isEqualTo(variables);
        assertThat(service.getPorts()).isEqualTo("5432:5432");
    }
    
    @Test
    void service_WithNullValues_ShouldHandleGracefully() {
        // Given
        Service service = new Service("postgres", "postgres:13");
        
        // When & Then - Test that null values are handled
        service.setAlias(null);
        assertThat(service.getAlias()).isNull();
        
        service.setCommand(null);
        assertThat(service.getCommand()).isNull();
        
        service.setVariables(null);
        assertThat(service.getVariables()).isNull();
        
        service.setPorts(null);
        assertThat(service.getPorts()).isNull();
    }
    
    // ========== PipelineConfiguration Class Tests ==========
    
    @Test
    void pipelineConfiguration_Constructor_ShouldInitializeFields() {
        // Given
        List<Stage> stages = Arrays.asList(new Stage("build", Arrays.asList()));
        
        // When
        PipelineConfiguration config = new PipelineConfiguration(stages);
        
        // Then
        assertThat(config.getStages()).isEqualTo(stages);
    }
    
    @Test
    void pipelineConfiguration_SettersAndGetters_ShouldWorkCorrectly() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList());
        
        // When & Then - Test all setters and getters
        Map<String, String> variables = new HashMap<>();
        variables.put("MAVEN_OPTS", "-Xmx1024m");
        config.setVariables(variables);
        assertThat(config.getVariables()).isEqualTo(variables);
        
        Map<String, Object> defaultConfig = new HashMap<>();
        defaultConfig.put("image", "openjdk:11");
        config.setDefaultConfig(defaultConfig);
        assertThat(config.getDefaultConfig()).isEqualTo(defaultConfig);
    }
    
    @Test
    void pipelineConfiguration_Equals_ShouldWorkCorrectly() {
        // Given
        PipelineConfiguration config1 = new PipelineConfiguration(Arrays.asList());
        PipelineConfiguration config2 = new PipelineConfiguration(Arrays.asList());
        PipelineConfiguration config3 = new PipelineConfiguration(Arrays.asList(new Stage("build", Arrays.asList())));
        
        // When & Then
        assertThat(config1).isEqualTo(config2);
        assertThat(config1).isNotEqualTo(config3);
        assertThat(config1).isNotEqualTo(null);
        assertThat(config1).isNotEqualTo("not a config");
        
        // Test with different fields
        Map<String, String> vars1 = new HashMap<>();
        vars1.put("KEY1", "value1");
        Map<String, String> vars2 = new HashMap<>();
        vars2.put("KEY1", "value1");
        config1.setVariables(vars1);
        config2.setVariables(vars2);
        assertThat(config1).isEqualTo(config2);
        
        vars2.put("KEY2", "value2");
        config2.setVariables(vars2);
        assertThat(config1).isNotEqualTo(config2);
    }
    
    @Test
    void pipelineConfiguration_HashCode_ShouldWorkCorrectly() {
        // Given
        PipelineConfiguration config1 = new PipelineConfiguration(Arrays.asList());
        PipelineConfiguration config2 = new PipelineConfiguration(Arrays.asList());
        PipelineConfiguration config3 = new PipelineConfiguration(Arrays.asList(new Stage("build", Arrays.asList())));
        
        // When & Then
        assertThat(config1.hashCode()).isEqualTo(config2.hashCode());
        assertThat(config1.hashCode()).isNotEqualTo(config3.hashCode());
        
        // Hash code should be consistent
        int hash1 = config1.hashCode();
        int hash2 = config1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void pipelineConfiguration_ToString_ShouldContainRelevantInformation() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(new Stage("build", Arrays.asList())));
        config.setVariables(Map.of("MAVEN_OPTS", "-Xmx1024m"));
        
        // When
        String toString = config.toString();
        
        // Then
        assertThat(toString).contains("build");
    }
    
    @Test
    void pipelineConfiguration_WithComplexConfiguration_ShouldWorkCorrectly() {
        // Given
        List<Stage> stages = Arrays.asList(
            new Stage("build", Arrays.asList(new Job("compile", "build", Arrays.asList("mvn compile")))),
            new Stage("test", Arrays.asList(new Job("unit-test", "test", Arrays.asList("mvn test"))))
        );
        PipelineConfiguration config = new PipelineConfiguration(stages);
        
        // When - Set all optional fields
        Map<String, String> variables = new HashMap<>();
        variables.put("MAVEN_OPTS", "-Xmx2048m");
        variables.put("JAVA_HOME", "/usr/lib/jvm/java-11");
        config.setVariables(variables);
        
        Map<String, Object> defaultConfig = new HashMap<>();
        defaultConfig.put("image", "openjdk:11-jdk");
        defaultConfig.put("before_script", "apt-get update");
        config.setDefaultConfig(defaultConfig);
        
        // Then - Verify all fields are set correctly
        assertThat(config.getStages()).isEqualTo(stages);
        assertThat(config.getVariables()).isEqualTo(variables);
        assertThat(config.getDefaultConfig()).isEqualTo(defaultConfig);
    }
    
    @Test
    void pipelineConfiguration_WithNullValues_ShouldHandleGracefully() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration(null);
        
        // When & Then - Test that null values are handled
        assertThat(config.getStages()).isNull();
        
        config.setVariables(null);
        assertThat(config.getVariables()).isNull();
        
        config.setDefaultConfig(null);
        assertThat(config.getDefaultConfig()).isNull();
    }
    
    // ========== ValidationError Class Tests ==========
    
    @Test
    void validationError_Constructor_ShouldInitializeFields() {
        // Given
        String filePath = "test.yaml";
        int lineNumber = 5;
        int columnNumber = 10;
        String message = "Test error message";
        ErrorType errorType = ErrorType.DUPLICATE_VALUE;
        
        // When
        ValidationError error = new ValidationError(filePath, lineNumber, columnNumber, message, errorType);
        
        // Then
        assertThat(error.getFilePath()).isEqualTo(filePath);
        assertThat(error.getLineNumber()).isEqualTo(lineNumber);
        assertThat(error.getColumnNumber()).isEqualTo(columnNumber);
        assertThat(error.getMessage()).isEqualTo(message);
        assertThat(error.getErrorType()).isEqualTo(errorType);
    }
    
    @Test
    void validationError_GetFormattedMessage_ShouldFormatCorrectly() {
        // Given
        ValidationError error = new ValidationError("test.yaml", 5, 10, "Test error message", ErrorType.DUPLICATE_VALUE);
        
        // When
        String formattedMessage = error.getFormattedMessage();
        
        // Then
        assertThat(formattedMessage).isEqualTo("test.yaml:5:10: Test error message");
    }
    
    @Test
    void validationError_ToString_ShouldContainRelevantInformation() {
        // Given
        ValidationError error = new ValidationError("test.yaml", 5, 10, "Test error message", ErrorType.DUPLICATE_VALUE);
        
        // When
        String toString = error.toString();
        
        // Then
        assertThat(toString).contains("test.yaml");
        assertThat(toString).contains("Test error message");
    }
    
    @Test
    void validationError_Equals_ShouldWorkCorrectly() {
        // Given
        ValidationError error1 = new ValidationError("test.yaml", 5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        ValidationError error2 = new ValidationError("test.yaml", 5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        ValidationError error3 = new ValidationError("different.yaml", 5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        
        // When & Then
        assertThat(error1).isEqualTo(error2);
        assertThat(error1).isNotEqualTo(error3);
        assertThat(error1).isNotEqualTo(null);
        assertThat(error1).isNotEqualTo("not an error");
        
        // Test with different fields
        ValidationError error4 = new ValidationError("test.yaml", 6, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        assertThat(error1).isNotEqualTo(error4);
        
        ValidationError error5 = new ValidationError("test.yaml", 5, 11, "Test error", ErrorType.DUPLICATE_VALUE);
        assertThat(error1).isNotEqualTo(error5);
        
        ValidationError error6 = new ValidationError("test.yaml", 5, 10, "Different error", ErrorType.DUPLICATE_VALUE);
        assertThat(error1).isNotEqualTo(error6);
        
        ValidationError error7 = new ValidationError("test.yaml", 5, 10, "Test error", ErrorType.MISSING_FIELD);
        assertThat(error1).isNotEqualTo(error7);
    }
    
    @Test
    void validationError_HashCode_ShouldWorkCorrectly() {
        // Given
        ValidationError error1 = new ValidationError("test.yaml", 5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        ValidationError error2 = new ValidationError("test.yaml", 5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        ValidationError error3 = new ValidationError("different.yaml", 5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        
        // When & Then
        assertThat(error1.hashCode()).isEqualTo(error2.hashCode());
        assertThat(error1.hashCode()).isNotEqualTo(error3.hashCode());
        
        // Hash code should be consistent
        int hash1 = error1.hashCode();
        int hash2 = error1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    // ========== ValidationResult Class Tests ==========
    
    @Test
    void validationResult_Constructor_ShouldInitializeFields() {
        // Given
        String filePath = "test.yaml";
        
        // When
        ValidationResult result = new ValidationResult(filePath);
        
        // Then
        assertThat(result.getFilePath()).isEqualTo(filePath);
        assertThat(result.getErrors()).isEmpty();
        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrorCount()).isEqualTo(0);
    }
    
    @Test
    void validationResult_AddError_ShouldWorkCorrectly() {
        // Given
        ValidationResult result = new ValidationResult("test.yaml");
        
        // When
        result.addError(5, 10, "Test error message", ErrorType.DUPLICATE_VALUE);
        
        // Then
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(1);
        
        ValidationError error = result.getErrors().get(0);
        assertThat(error.getFilePath()).isEqualTo("test.yaml");
        assertThat(error.getLineNumber()).isEqualTo(5);
        assertThat(error.getColumnNumber()).isEqualTo(10);
        assertThat(error.getMessage()).isEqualTo("Test error message");
        assertThat(error.getErrorType()).isEqualTo(ErrorType.DUPLICATE_VALUE);
    }
    
    @Test
    void validationResult_AddMultipleErrors_ShouldWorkCorrectly() {
        // Given
        ValidationResult result = new ValidationResult("test.yaml");
        
        // When
        result.addError(5, 10, "Error 1", ErrorType.DUPLICATE_VALUE);
        result.addError(6, 15, "Error 2", ErrorType.MISSING_FIELD);
        result.addError(7, 20, "Error 3", ErrorType.INVALID_REFERENCE);
        
        // Then
        assertThat(result.getErrors()).hasSize(3);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCount()).isEqualTo(3);
    }
    
    @Test
    void validationResult_GetFormattedErrors_ShouldFormatCorrectly() {
        // Given
        ValidationResult result = new ValidationResult("test.yaml");
        result.addError(5, 10, "Error 1", ErrorType.DUPLICATE_VALUE);
        result.addError(6, 15, "Error 2", ErrorType.MISSING_FIELD);
        
        // When
        List<String> formattedErrors = result.getFormattedErrors();
        
        // Then
        assertThat(formattedErrors).hasSize(2);
        assertThat(formattedErrors).contains("test.yaml:5:10: Error 1");
        assertThat(formattedErrors).contains("test.yaml:6:15: Error 2");
    }
    
    @Test
    void validationResult_GetSummary_ShouldWorkCorrectly() {
        // Given
        ValidationResult result = new ValidationResult("test.yaml");
        result.addError(5, 10, "Error 1", ErrorType.DUPLICATE_VALUE);
        result.addError(6, 15, "Error 2", ErrorType.MISSING_FIELD);
        
        // When
        String summary = result.getSummary();
        
        // Then
        assertThat(summary).contains("test.yaml");
        assertThat(summary).contains("2 error(s)");
    }
    
    @Test
    void validationResult_HasErrors_ShouldWorkCorrectly() {
        // Given
        ValidationResult emptyResult = new ValidationResult("test.yaml");
        ValidationResult errorResult = new ValidationResult("test.yaml");
        errorResult.addError(5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        
        // When & Then
        assertThat(emptyResult.hasErrors()).isFalse();
        assertThat(errorResult.hasErrors()).isTrue();
    }
    
    @Test
    void validationResult_Equals_ShouldWorkCorrectly() {
        // Given
        ValidationResult result1 = new ValidationResult("test.yaml");
        ValidationResult result2 = new ValidationResult("test.yaml");
        ValidationResult result3 = new ValidationResult("different.yaml");
        
        // When & Then
        assertThat(result1).isEqualTo(result2);
        assertThat(result1).isNotEqualTo(result3);
        assertThat(result1).isNotEqualTo(null);
        assertThat(result1).isNotEqualTo("not a result");
        
        // Test with different errors
        result1.addError(5, 10, "Error 1", ErrorType.DUPLICATE_VALUE);
        result2.addError(5, 10, "Error 1", ErrorType.DUPLICATE_VALUE);
        assertThat(result1).isEqualTo(result2);
        
        result2.addError(6, 15, "Error 2", ErrorType.MISSING_FIELD);
        assertThat(result1).isNotEqualTo(result2);
    }
    
    @Test
    void validationResult_HashCode_ShouldWorkCorrectly() {
        // Given
        ValidationResult result1 = new ValidationResult("test.yaml");
        ValidationResult result2 = new ValidationResult("test.yaml");
        ValidationResult result3 = new ValidationResult("different.yaml");
        
        // When & Then
        assertThat(result1.hashCode()).isEqualTo(result2.hashCode());
        assertThat(result1.hashCode()).isNotEqualTo(result3.hashCode());
        
        // Hash code should be consistent
        int hash1 = result1.hashCode();
        int hash2 = result1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void validationResult_ToString_ShouldContainRelevantInformation() {
        // Given
        ValidationResult result = new ValidationResult("test.yaml");
        result.addError(5, 10, "Test error", ErrorType.DUPLICATE_VALUE);
        
        // When
        String toString = result.toString();
        
        // Then
        assertThat(toString).contains("test.yaml");
        assertThat(toString).contains("Test error");
    }
    
    // ========== ParseResult Class Tests ==========
    
    @Test
    void parseResult_Constructor_ShouldInitializeFields() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        // When
        ParseResult<PipelineConfiguration> result = new ParseResult<>(config, validationResult);
        
        // Then
        assertThat(result.getResult()).isEqualTo(config);
        assertThat(result.getValidationResult()).isEqualTo(validationResult);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.isFailure()).isFalse();
    }
    
    @Test
    void parseResult_WithNullResult_ShouldIndicateFailure() {
        // Given
        ValidationResult validationResult = new ValidationResult("test.yaml");
        validationResult.addError(5, 10, "Parse error", ErrorType.PARSE_ERROR);
        
        // When
        ParseResult<PipelineConfiguration> result = new ParseResult<>(null, validationResult);
        
        // Then
        assertThat(result.getResult()).isNull();
        assertThat(result.getValidationResult()).isEqualTo(validationResult);
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.isFailure()).isTrue();
    }
    
    @Test
    void parseResult_GetResultOrThrow_WithSuccess_ShouldReturnResult() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        ValidationResult validationResult = new ValidationResult("test.yaml");
        ParseResult<PipelineConfiguration> result = new ParseResult<>(config, validationResult);
        
        // When
        PipelineConfiguration actualConfig = result.getResultOrThrow();
        
        // Then
        assertThat(actualConfig).isEqualTo(config);
    }
    
    @Test
    void parseResult_GetResultOrThrow_WithFailure_ShouldThrowException() {
        // Given
        ValidationResult validationResult = new ValidationResult("test.yaml");
        validationResult.addError(5, 10, "Parse error", ErrorType.PARSE_ERROR);
        ParseResult<PipelineConfiguration> result = new ParseResult<>(null, validationResult);
        
        // When & Then
        assertThatThrownBy(() -> result.getResultOrThrow())
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Parsing failed");
    }
    
    @Test
    void parseResult_Equals_ShouldWorkCorrectly() {
        // Given
        PipelineConfiguration config1 = new PipelineConfiguration();
        PipelineConfiguration config2 = new PipelineConfiguration();
        ValidationResult validationResult1 = new ValidationResult("test.yaml");
        ValidationResult validationResult2 = new ValidationResult("test.yaml");
        ValidationResult validationResult3 = new ValidationResult("different.yaml");
        
        ParseResult<PipelineConfiguration> result1 = new ParseResult<>(config1, validationResult1);
        ParseResult<PipelineConfiguration> result2 = new ParseResult<>(config2, validationResult2);
        ParseResult<PipelineConfiguration> result3 = new ParseResult<>(config1, validationResult3);
        
        // When & Then
        assertThat(result1).isEqualTo(result2);
        assertThat(result1).isNotEqualTo(result3);
        assertThat(result1).isNotEqualTo(null);
        assertThat(result1).isNotEqualTo("not a result");
    }
    
    @Test
    void parseResult_HashCode_ShouldWorkCorrectly() {
        // Given
        PipelineConfiguration config1 = new PipelineConfiguration();
        PipelineConfiguration config2 = new PipelineConfiguration();
        ValidationResult validationResult1 = new ValidationResult("test.yaml");
        ValidationResult validationResult2 = new ValidationResult("test.yaml");
        ValidationResult validationResult3 = new ValidationResult("different.yaml");
        
        ParseResult<PipelineConfiguration> result1 = new ParseResult<>(config1, validationResult1);
        ParseResult<PipelineConfiguration> result2 = new ParseResult<>(config2, validationResult2);
        ParseResult<PipelineConfiguration> result3 = new ParseResult<>(config1, validationResult3);
        
        // When & Then
        assertThat(result1.hashCode()).isEqualTo(result2.hashCode());
        assertThat(result1.hashCode()).isNotEqualTo(result3.hashCode());
        
        // Hash code should be consistent
        int hash1 = result1.hashCode();
        int hash2 = result1.hashCode();
        assertThat(hash1).isEqualTo(hash2);
    }
    
    @Test
    void parseResult_ToString_ShouldContainRelevantInformation() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        ValidationResult validationResult = new ValidationResult("test.yaml");
        ParseResult<PipelineConfiguration> result = new ParseResult<>(config, validationResult);
        
        // When
        String toString = result.toString();
        
        // Then
        assertThat(toString).contains("test.yaml");
    }
}
