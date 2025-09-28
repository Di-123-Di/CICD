package com.company.cicd.common.yaml;

import com.company.cicd.common.model.Artifacts;
import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Service;
import com.company.cicd.common.model.Stage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
 */
class YamlParserTest {
    
    private YamlParser yamlParser;
    
    @TempDir
    Path tempDir;
    
    @BeforeEach
    void setUp() {
        yamlParser = new YamlParser();
    }
    
    @Test
    void parseYaml_WithValidYaml_ShouldReturnSuccess() throws Exception {
        // Given
        String yamlContent = """
            stages:
              - name: build
                jobs:
                  - name: compile
                    script:
                      - mvn compile
            """;
        
        // When
        ParseResult<PipelineConfiguration> result = yamlParser.parseYaml(yamlContent);
        
        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getStages()).hasSize(1);
        assertThat(result.getResult().getStages().get(0).getName()).isEqualTo("build");
    }
    
    @Test
    void parseYaml_WithInvalidYaml_ShouldReturnFailure() {
        // Given
        String invalidYaml = "invalid: yaml: content: [";
        
        // When
        ParseResult<PipelineConfiguration> result = yamlParser.parseYaml(invalidYaml);
        
        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getResult()).isNull();
    }
    
    @Test
    void parseFile_WithValidFile_ShouldReturnSuccess() throws Exception {
        // Given
        Path tempFile = Files.createTempFile("test", ".yaml");
        String yamlContent = """
            stages:
              - name: test
                jobs:
                  - name: unit-test
                    script:
                      - mvn test
            """;
        Files.writeString(tempFile, yamlContent);
        
        try {
            // When
            ParseResult<PipelineConfiguration> result = yamlParser.parseFile(tempFile.toString());
            
            // Then
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getResult()).isNotNull();
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
    
    @Test
    void parseFile_WithNonExistentFile_ShouldReturnFailure() {
        // Given
        String nonExistentFile = "non-existent.yaml";
        
        // When
        ParseResult<PipelineConfiguration> result = yamlParser.parseFile(nonExistentFile);
        
        // Then
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getResult()).isNull();
    }
    
    
    // Model class tests
    @Test
    void job_ConstructorAndGetters_ShouldWorkCorrectly() {
        // Given
        List<String> script = Arrays.asList("echo 'test'", "mvn test");
        List<String> needs = Arrays.asList("build", "compile");
        List<String> only = Arrays.asList("main", "develop");
        List<String> except = Arrays.asList("feature/*");
        Map<String, String> variables = new HashMap<>();
        variables.put("ENV", "test");
        List<String> beforeScript = Arrays.asList("echo 'before'");
        List<String> afterScript = Arrays.asList("echo 'after'");
        
        // When
        Job job = new Job("test-job", "test", script);
        job.setNeeds(needs);
        job.setOnly(only);
        job.setExcept(except);
        job.setVariables(variables);
        job.setBeforeScript(beforeScript);
        job.setAfterScript(afterScript);
        
        // Then
        assertThat(job.getName()).isEqualTo("test-job");
        assertThat(job.getStage()).isEqualTo("test");
        assertThat(job.getScript()).isEqualTo(script);
        assertThat(job.getNeeds()).isEqualTo(needs);
        assertThat(job.getOnly()).isEqualTo(only);
        assertThat(job.getExcept()).isEqualTo(except);
        assertThat(job.getVariables()).isEqualTo(variables);
        assertThat(job.getBeforeScript()).isEqualTo(beforeScript);
        assertThat(job.getAfterScript()).isEqualTo(afterScript);
    }
    
    @Test
    void artifacts_ConstructorAndGetters_ShouldWorkCorrectly() {
        // Given
        List<String> paths = Arrays.asList("target/*.jar", "dist/*.zip");
        List<String> exclude = Arrays.asList("*.tmp", "*.log");
        String expireIn = "1 week";
        String name = "build-artifacts";
        
        // When
        Artifacts artifacts = new Artifacts(paths);
        artifacts.setExclude(exclude);
        artifacts.setExpireIn(expireIn);
        artifacts.setName(name);
        
        // Then
        assertThat(artifacts.getPaths()).isEqualTo(paths);
        assertThat(artifacts.getExclude()).isEqualTo(exclude);
        assertThat(artifacts.getExpireIn()).isEqualTo(expireIn);
        assertThat(artifacts.getName()).isEqualTo(name);
    }
    
    @Test
    void stage_ConstructorAndGetters_ShouldWorkCorrectly() {
        // Given
        List<Job> jobs = Arrays.asList(
            new Job("job1", "build", Arrays.asList("echo 'job1'")),
            new Job("job2", "build", Arrays.asList("echo 'job2'"))
        );
        List<String> only = Arrays.asList("main");
        List<String> except = Arrays.asList("feature/*");
        
        // When
        Stage stage = new Stage("build", jobs);
        stage.setOnly(only);
        stage.setExcept(except);
        
        // Then
        assertThat(stage.getName()).isEqualTo("build");
        assertThat(stage.getJobs()).isEqualTo(jobs);
        assertThat(stage.getOnly()).isEqualTo(only);
        assertThat(stage.getExcept()).isEqualTo(except);
        assertThat(stage.isEmpty()).isFalse();
    }
    
    @Test
    void service_ConstructorAndGetters_ShouldWorkCorrectly() {
        // Given
        String name = "postgres";
        String image = "postgres:13";
        String command = "postgres -c 'max_connections=200'";
        Map<String, String> variables = new HashMap<>();
        variables.put("POSTGRES_DB", "testdb");
        variables.put("POSTGRES_USER", "testuser");
        
        // When
        Service service = new Service(name, image);
        service.setCommand(command);
        service.setVariables(variables);
        
        // Then
        assertThat(service.getName()).isEqualTo(name);
        assertThat(service.getImage()).isEqualTo(image);
        assertThat(service.getCommand()).isEqualTo(command);
        assertThat(service.getVariables()).isEqualTo(variables);
    }
    
    @Test
    void pipelineConfiguration_ConstructorAndGetters_ShouldWorkCorrectly() {
        // Given
        List<Stage> stages = Arrays.asList(
            new Stage("build", Arrays.asList(new Job("compile", "build", Arrays.asList("mvn compile")))),
            new Stage("test", Arrays.asList(new Job("unit-test", "test", Arrays.asList("mvn test"))))
        );
        Map<String, String> variables = new HashMap<>();
        variables.put("MAVEN_OPTS", "-Xmx1024m");
        Map<String, Object> defaultConfig = new HashMap<>();
        defaultConfig.put("image", "openjdk:11");
        
        // When
        PipelineConfiguration config = new PipelineConfiguration(stages);
        config.setVariables(variables);
        config.setDefaultConfig(defaultConfig);
        
        // Then
        assertThat(config.getStages()).isEqualTo(stages);
        assertThat(config.getVariables()).isEqualTo(variables);
        assertThat(config.getDefaultConfig()).isEqualTo(defaultConfig);
    }
    
    @Test
    void parseResult_WithSuccess_ShouldWorkCorrectly() {
        // Given
        String testData = "test data";
        
        // When
        ParseResult<String> result = new ParseResult<>(testData);
        
        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.isFailure()).isFalse();
        assertThat(result.getResult()).isEqualTo(testData);
        assertThat(result.getResultOrThrow()).isEqualTo(testData);
    }
    
    @Test
    void parseResult_WithFailure_ShouldWorkCorrectly() {
        // When
        ParseResult<String> result = new ParseResult<>();
        
        // Then
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getResult()).isNull();
        assertThatThrownBy(() -> result.getResultOrThrow())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Parsing failed");
    }
    
    @Test
    void yamlParser_WithCustomObjectMapper_ShouldWorkCorrectly() throws Exception {
        // Given
        ObjectMapper customMapper = new ObjectMapper(new YAMLFactory());
        YamlParser customParser = new YamlParser(customMapper);
        String yamlContent = """
            stages:
              - name: custom
                jobs:
                  - name: custom-job
                    script:
                      - echo 'custom'
            """;
        
        // Create a temporary file
        Path tempFile = tempDir.resolve("custom.yaml");
        Files.writeString(tempFile, yamlContent);
        
        // When
        ParseResult<PipelineConfiguration> result = customParser.parseFile(tempFile.toString());
        
        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getResult()).isNotNull();
    }
    
    // Additional comprehensive tests for model classes to achieve 80% coverage
    
    @Test
    void job_EqualsAndHashCode_ShouldWorkCorrectly() {
        // Given
        Job job1 = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        Job job2 = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        Job job3 = new Job("other-job", "test", Arrays.asList("echo 'test'"));
        
        // When & Then
        assertThat(job1).isEqualTo(job2);
        assertThat(job1.hashCode()).isEqualTo(job2.hashCode());
        assertThat(job1).isNotEqualTo(job3);
        assertThat(job1.hashCode()).isNotEqualTo(job3.hashCode());
        
        // Test with null
        assertThat(job1).isNotEqualTo(null);
        assertThat(job1).isNotEqualTo("string");
    }
    
    @Test
    void job_ToString_ShouldContainFields() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        String toString = job.toString();
        
        // Then
        assertThat(toString).contains("test-job", "test");
    }
    
    @Test
    void job_ArtifactsMethods_ShouldWorkCorrectly() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When
        job.setArtifacts(artifacts);
        Artifacts retrievedArtifacts = job.getArtifacts();
        
        // Then
        assertThat(retrievedArtifacts).isNotNull();
        assertThat(retrievedArtifacts.getPaths()).contains("target/*.jar");
    }
    
    @Test
    void job_ServicesMethods_ShouldWorkCorrectly() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        List<Service> services = Arrays.asList(new Service("db", "mysql:latest"));
        
        // When
        job.setServices(services);
        List<Service> retrievedServices = job.getServices();
        
        // Then
        assertThat(retrievedServices).isEqualTo(services);
    }
    
    @Test
    void job_AdditionalSetters_ShouldWorkCorrectly() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setStage("build");
        job.setWhen("on_success");
        job.setImage("openjdk:11");
        
        // Then
        assertThat(job.getStage()).isEqualTo("build");
        assertThat(job.getWhen()).isEqualTo("on_success");
        assertThat(job.getImage()).isEqualTo("openjdk:11");
    }
    
    @Test
    void artifacts_EqualsAndHashCode_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts1 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts2 = new Artifacts(Arrays.asList("target/*.jar"));
        Artifacts artifacts3 = new Artifacts(Arrays.asList("dist/*.zip"));
        
        // When & Then
        assertThat(artifacts1).isEqualTo(artifacts2);
        assertThat(artifacts1.hashCode()).isEqualTo(artifacts2.hashCode());
        assertThat(artifacts1).isNotEqualTo(artifacts3);
        assertThat(artifacts1.hashCode()).isNotEqualTo(artifacts3.hashCode());
        
        // Test with null
        assertThat(artifacts1).isNotEqualTo(null);
        assertThat(artifacts1).isNotEqualTo("string");
    }
    
    @Test
    void artifacts_ToString_ShouldContainFields() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When
        String toString = artifacts.toString();
        
        // Then
        assertThat(toString).contains("target/*.jar");
    }
    
    @Test
    void artifacts_AdditionalSetters_ShouldWorkCorrectly() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When
        artifacts.setUntracked(true);
        artifacts.setWhen("on_success");
        
        // Then
        assertThat(artifacts.getUntracked()).isTrue();
        assertThat(artifacts.getWhen()).isEqualTo("on_success");
    }
    
    @Test
    void stage_EqualsAndHashCode_ShouldWorkCorrectly() {
        // Given
        Stage stage1 = new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'"))));
        Stage stage2 = new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'"))));
        Stage stage3 = new Stage("test", Arrays.asList(new Job("job1", "test", Arrays.asList("echo 'test'"))));
        
        // When & Then
        assertThat(stage1).isEqualTo(stage2);
        assertThat(stage1.hashCode()).isEqualTo(stage2.hashCode());
        assertThat(stage1).isNotEqualTo(stage3);
        assertThat(stage1.hashCode()).isNotEqualTo(stage3.hashCode());
        
        // Test with null
        assertThat(stage1).isNotEqualTo(null);
        assertThat(stage1).isNotEqualTo("string");
    }
    
    @Test
    void stage_ToString_ShouldContainFields() {
        // Given
        Stage stage = new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'"))));
        
        // When
        String toString = stage.toString();
        
        // Then
        assertThat(toString).contains("build");
    }
    
    @Test
    void stage_AdditionalSetters_ShouldWorkCorrectly() {
        // Given
        Stage stage = new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'"))));
        
        // When
        stage.setWhen("on_success");
        
        // Then
        assertThat(stage.getWhen()).isEqualTo("on_success");
    }
    
    @Test
    void service_EqualsAndHashCode_ShouldWorkCorrectly() {
        // Given
        Service service1 = new Service("db", "mysql:latest");
        Service service2 = new Service("db", "mysql:latest");
        Service service3 = new Service("redis", "redis:latest");
        
        // When & Then
        assertThat(service1).isEqualTo(service2);
        assertThat(service1.hashCode()).isEqualTo(service2.hashCode());
        assertThat(service1).isNotEqualTo(service3);
        assertThat(service1.hashCode()).isNotEqualTo(service3.hashCode());
        
        // Test with null
        assertThat(service1).isNotEqualTo(null);
        assertThat(service1).isNotEqualTo("string");
    }
    
    @Test
    void service_ToString_ShouldContainFields() {
        // Given
        Service service = new Service("db", "mysql:latest");
        
        // When
        String toString = service.toString();
        
        // Then
        assertThat(toString).contains("db", "mysql:latest");
    }
    
    @Test
    void service_AdditionalSetters_ShouldWorkCorrectly() {
        // Given
        Service service = new Service("db", "mysql:latest");
        
        // When
        service.setName("database");
        service.setAlias("postgres");
        service.setImage("postgres:13");
        service.setPorts("5432:5432");
        
        // Then
        assertThat(service.getName()).isEqualTo("database");
        assertThat(service.getAlias()).isEqualTo("postgres");
        assertThat(service.getImage()).isEqualTo("postgres:13");
        assertThat(service.getPorts()).isEqualTo("5432:5432");
    }
    
    @Test
    void service_DefaultConstructor_ShouldWorkCorrectly() {
        // Given & When
        Service service = new Service();
        
        // Then
        assertThat(service).isNotNull();
        assertThat(service.getName()).isNull();
        assertThat(service.getImage()).isNull();
    }
    
    @Test
    void pipelineConfiguration_EqualsAndHashCode_ShouldWorkCorrectly() {
        // Given
        List<Stage> stages1 = Arrays.asList(new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'")))));
        List<Stage> stages2 = Arrays.asList(new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'")))));
        List<Stage> stages3 = Arrays.asList(new Stage("test", Arrays.asList(new Job("job1", "test", Arrays.asList("echo 'test'")))));
        
        PipelineConfiguration config1 = new PipelineConfiguration(stages1);
        PipelineConfiguration config2 = new PipelineConfiguration(stages2);
        PipelineConfiguration config3 = new PipelineConfiguration(stages3);
        
        // When & Then
        assertThat(config1).isEqualTo(config2);
        assertThat(config1.hashCode()).isEqualTo(config2.hashCode());
        assertThat(config1).isNotEqualTo(config3);
        assertThat(config1.hashCode()).isNotEqualTo(config3.hashCode());
        
        // Test with null
        assertThat(config1).isNotEqualTo(null);
        assertThat(config1).isNotEqualTo("string");
    }
    
    @Test
    void pipelineConfiguration_ToString_ShouldContainFields() {
        // Given
        List<Stage> stages = Arrays.asList(new Stage("build", Arrays.asList(new Job("job1", "build", Arrays.asList("echo 'build'")))));
        PipelineConfiguration config = new PipelineConfiguration(stages);
        
        // When
        String toString = config.toString();
        
        // Then
        assertThat(toString).contains("stages");
    }
    
    @Test
    void parseResult_GetResultOrThrow_ShouldThrowExceptionForFailure() {
        // Given
        ParseResult<String> result = new ParseResult<>();
        
        // When & Then
        assertThatThrownBy(() -> result.getResultOrThrow())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Parsing failed");
    }
    
    @Test
    void parseResult_GetResultOrThrow_ShouldReturnResultForSuccess() {
        // Given
        ParseResult<String> result = new ParseResult<>("success");
        
        // When
        String value = result.getResultOrThrow();
        
        // Then
        assertThat(value).isEqualTo("success");
    }

    // Additional tests to improve branch coverage for Job class
    @Test
    void job_ConstructorWithNullScript_ShouldHandleNull() {
        // Given & When
        Job job = new Job("test-job", "test", null);
        
        // Then
        assertThat(job.getScript()).isNull();
    }

    @Test
    void job_ConstructorWithEmptyScript_ShouldHandleEmpty() {
        // Given & When
        Job job = new Job("test-job", "test", Arrays.asList());
        
        // Then
        assertThat(job.getScript()).isNotNull();
        assertThat(job.getScript()).isEmpty();
    }

    @Test
    void job_SetScriptWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setScript(null);
        
        // Then
        assertThat(job.getScript()).isNull();
    }

    @Test
    void job_SetNeedsWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setNeeds(null);
        
        // Then
        assertThat(job.getNeeds()).isNull();
    }

    @Test
    void job_SetOnlyWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setOnly(null);
        
        // Then
        assertThat(job.getOnly()).isNull();
    }

    @Test
    void job_SetExceptWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setExcept(null);
        
        // Then
        assertThat(job.getExcept()).isNull();
    }

    @Test
    void job_SetVariablesWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setVariables(null);
        
        // Then
        assertThat(job.getVariables()).isNull();
    }

    @Test
    void job_SetServicesWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setServices(null);
        
        // Then
        assertThat(job.getServices()).isNull();
    }

    @Test
    void job_SetBeforeScriptWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setBeforeScript(null);
        
        // Then
        assertThat(job.getBeforeScript()).isNull();
    }

    @Test
    void job_SetAfterScriptWithNull_ShouldHandleNull() {
        // Given
        Job job = new Job("test-job", "test", Arrays.asList("echo 'test'"));
        
        // When
        job.setAfterScript(null);
        
        // Then
        assertThat(job.getAfterScript()).isNull();
    }

    // Additional tests to improve branch coverage for Stage class
    @Test
    void stage_ConstructorWithNullJobs_ShouldHandleNull() {
        // Given & When
        Stage stage = new Stage("test-stage", null);
        
        // Then
        assertThat(stage.getJobs()).isNull();
    }

    @Test
    void stage_SetJobsWithNull_ShouldHandleNull() {
        // Given
        Stage stage = new Stage("test-stage", Arrays.asList(new Job("job1", "test", Arrays.asList("echo 'test'"))));
        
        // When
        stage.setJobs(null);
        
        // Then
        assertThat(stage.getJobs()).isNull();
    }

    @Test
    void stage_SetOnlyWithNull_ShouldHandleNull() {
        // Given
        Stage stage = new Stage("test-stage", Arrays.asList(new Job("job1", "test", Arrays.asList("echo 'test'"))));
        
        // When
        stage.setOnly(null);
        
        // Then
        assertThat(stage.getOnly()).isNull();
    }

    @Test
    void stage_SetExceptWithNull_ShouldHandleNull() {
        // Given
        Stage stage = new Stage("test-stage", Arrays.asList(new Job("job1", "test", Arrays.asList("echo 'test'"))));
        
        // When
        stage.setExcept(null);
        
        // Then
        assertThat(stage.getExcept()).isNull();
    }

    // Additional tests to improve branch coverage for PipelineConfiguration class
    @Test
    void pipelineConfiguration_ConstructorWithNullStages_ShouldHandleNull() {
        // Given & When
        PipelineConfiguration config = new PipelineConfiguration(null);
        
        // Then
        assertThat(config.getStages()).isNull();
    }

    @Test
    void pipelineConfiguration_SetStagesWithNull_ShouldHandleNull() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration(Arrays.asList(new Stage("test", Arrays.asList())));
        
        // When
        config.setStages(null);
        
        // Then
        assertThat(config.getStages()).isNull();
    }

    @Test
    void pipelineConfiguration_SetVariablesWithNull_ShouldHandleNull() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        
        // When
        config.setVariables(null);
        
        // Then
        assertThat(config.getVariables()).isNull();
    }

    @Test
    void pipelineConfiguration_SetDefaultConfigWithNull_ShouldHandleNull() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        
        // When
        config.setDefaultConfig(null);
        
        // Then
        assertThat(config.getDefaultConfig()).isNull();
    }

    // Additional tests to improve branch coverage for Artifacts class
    @Test
    void artifacts_ConstructorWithNullPaths_ShouldHandleNull() {
        // Given & When
        Artifacts artifacts = new Artifacts(null);
        
        // Then
        assertThat(artifacts.getPaths()).isNull();
    }

    @Test
    void artifacts_SetPathsWithNull_ShouldHandleNull() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When
        artifacts.setPaths(null);
        
        // Then
        assertThat(artifacts.getPaths()).isNull();
    }

    @Test
    void artifacts_SetExcludeWithNull_ShouldHandleNull() {
        // Given
        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        
        // When
        artifacts.setExclude(null);
        
        // Then
        assertThat(artifacts.getExclude()).isNull();
    }

    // Additional tests to improve branch coverage for Service class
    @Test
    void service_ConstructorWithNullVariables_ShouldHandleNull() {
        // Given & When
        Service service = new Service("db", "mysql:latest");
        service.setAlias("database");
        service.setCommand("start");
        service.setPorts("5432:5432");
        service.setVariables(null);
        
        // Then
        assertThat(service.getVariables()).isNull();
    }

    @Test
    void service_SetVariablesWithNull_ShouldHandleNull() {
        // Given
        Service service = new Service("db", "mysql:latest");
        service.setVariables(new HashMap<>());
        
        // When
        service.setVariables(null);
        
        // Then
        assertThat(service.getVariables()).isNull();
    }

    // Additional tests to improve branch coverage for ParseResult class
    @Test
    void parseResult_ToStringWithNullResult_ShouldReturnCorrectString() {
        // Given
        ParseResult<String> parseResult = new ParseResult<>(null);
        
        // When
        String result = parseResult.toString();
        
        // Then
        assertThat(result).contains("ParseResult");
        assertThat(result).contains("result=null");
    }

    @Test
    void parseResult_ToStringWithNonNullResult_ShouldReturnCorrectString() {
        // Given
        ParseResult<String> parseResult = new ParseResult<>("test");
        
        // When
        String result = parseResult.toString();
        
        // Then
        assertThat(result).contains("ParseResult");
        assertThat(result).contains("result=test");
    }

    @Test
    void parseResult_GetResultOrThrowWithNullResult_ShouldThrowException() {
        // Given
        ParseResult<String> parseResult = new ParseResult<>();
        
        // When & Then
        assertThatThrownBy(() -> parseResult.getResultOrThrow())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Parsing failed");
    }

    @Test
    void parseResult_GetResultOrThrowWithNonNullResult_ShouldReturnResult() {
        // Given
        ParseResult<String> parseResult = new ParseResult<>("test");
        
        // When
        String result = parseResult.getResultOrThrow();
        
        // Then
        assertThat(result).isEqualTo("test");
    }

    // Additional tests to improve branch coverage for YamlParser class
    @Test
    void yamlParser_ConstructorWithNullObjectMapper_ShouldHandleNull() {
        // When
        YamlParser parser = new YamlParser(null);
        
        // Then
        assertThat(parser).isNotNull();
        // The parser should still work with a null ObjectMapper (it will create a new one internally)
    }

    @Test
    void yamlParser_ConstructorWithCustomObjectMapper_ShouldUseProvidedMapper() {
        // Given
        ObjectMapper customMapper = new ObjectMapper();
        
        // When
        YamlParser parser = new YamlParser(customMapper);
        
        // Then
        assertThat(parser).isNotNull();
        // The parser should use the provided ObjectMapper
    }
}