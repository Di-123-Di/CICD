package com.company.cicd.pipeline.dto;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JobExecutionRequestTest {

    @Test
    void defaultConstructor_ShouldCreateEmptyRequest() {
        // When
        JobExecutionRequest request = new JobExecutionRequest();

        // Then
        assertThat(request.getJobId()).isNull();
        assertThat(request.getJobName()).isNull();
        assertThat(request.getStage()).isNull();
        assertThat(request.getImage()).isNull();
        assertThat(request.getScript()).isNull();
        assertThat(request.getNeeds()).isNull();
        assertThat(request.getWorkingDirectory()).isNull();
        assertThat(request.getEnvironment()).isNull();
    }

    @Test
    void parameterizedConstructor_WithValidData_ShouldSetFields() {
        // Given
        String jobName = "test-job";
        String stage = "build";
        String image = "maven:3.8.5-openjdk-17";
        List<String> script = Arrays.asList("mvn clean", "mvn compile");
        List<String> needs = Arrays.asList("job-1", "job-2");

        // When
        JobExecutionRequest request = new JobExecutionRequest(jobName, stage, image, script, needs);

        // Then
        assertThat(request.getJobName()).isEqualTo(jobName);
        assertThat(request.getStage()).isEqualTo(stage);
        assertThat(request.getImage()).isEqualTo(image);
        assertThat(request.getScript()).isNotSameAs(script);
        assertThat(request.getScript()).hasSameSizeAs(script);
        assertThat(request.getNeeds()).isNotSameAs(needs);
        assertThat(request.getNeeds()).hasSameSizeAs(needs);
    }

    @Test
    void parameterizedConstructor_WithNullScript_ShouldSetScriptToNull() {
        // Given
        String jobName = "test-job";
        String stage = "build";
        String image = "maven:3.8.5-openjdk-17";
        List<String> needs = Arrays.asList("job-1");

        // When
        JobExecutionRequest request = new JobExecutionRequest(jobName, stage, image, null, needs);

        // Then
        assertThat(request.getScript()).isNull();
        assertThat(request.getNeeds()).isNotSameAs(needs);
    }

    @Test
    void parameterizedConstructor_WithNullNeeds_ShouldSetNeedsToNull() {
        // Given
        String jobName = "test-job";
        String stage = "build";
        String image = "maven:3.8.5-openjdk-17";
        List<String> script = Arrays.asList("mvn clean");

        // When
        JobExecutionRequest request = new JobExecutionRequest(jobName, stage, image, script, null);

        // Then
        assertThat(request.getScript()).isNotSameAs(script);
        assertThat(request.getNeeds()).isNull();
    }

    @Test
    void getScript_WithNullScript_ShouldReturnNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setScript(null);

        // When
        List<String> result = request.getScript();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getScript_WithNonNullScript_ShouldReturnDefensiveCopy() {
        // Given
        List<String> originalScript = Arrays.asList("mvn clean", "mvn compile");
        JobExecutionRequest request = new JobExecutionRequest();
        request.setScript(originalScript);

        // When
        List<String> result = request.getScript();

        // Then
        assertThat(result).isNotSameAs(originalScript);
        assertThat(result).hasSameSizeAs(originalScript);
    }

    @Test
    void setScript_WithNull_ShouldSetToNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setScript(Arrays.asList("mvn clean"));

        // When
        request.setScript(null);

        // Then
        assertThat(request.getScript()).isNull();
    }

    @Test
    void setScript_WithNonNull_ShouldCreateDefensiveCopy() {
        // Given
        List<String> originalScript = Arrays.asList("mvn clean", "mvn compile");
        JobExecutionRequest request = new JobExecutionRequest();

        // When
        request.setScript(originalScript);

        // Then
        assertThat(request.getScript()).isNotSameAs(originalScript);
        assertThat(request.getScript()).hasSameSizeAs(originalScript);
    }

    @Test
    void getNeeds_WithNullNeeds_ShouldReturnNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setNeeds(null);

        // When
        List<String> result = request.getNeeds();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getNeeds_WithNonNullNeeds_ShouldReturnDefensiveCopy() {
        // Given
        List<String> originalNeeds = Arrays.asList("job-1", "job-2");
        JobExecutionRequest request = new JobExecutionRequest();
        request.setNeeds(originalNeeds);

        // When
        List<String> result = request.getNeeds();

        // Then
        assertThat(result).isNotSameAs(originalNeeds);
        assertThat(result).hasSameSizeAs(originalNeeds);
    }

    @Test
    void setNeeds_WithNull_ShouldSetToNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setNeeds(Arrays.asList("job-1"));

        // When
        request.setNeeds(null);

        // Then
        assertThat(request.getNeeds()).isNull();
    }

    @Test
    void setNeeds_WithNonNull_ShouldCreateDefensiveCopy() {
        // Given
        List<String> originalNeeds = Arrays.asList("job-1", "job-2");
        JobExecutionRequest request = new JobExecutionRequest();

        // When
        request.setNeeds(originalNeeds);

        // Then
        assertThat(request.getNeeds()).isNotSameAs(originalNeeds);
        assertThat(request.getNeeds()).hasSameSizeAs(originalNeeds);
    }

    @Test
    void getEnvironment_WithNullEnvironment_ShouldReturnNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setEnvironment(null);

        // When
        Map<String, String> result = request.getEnvironment();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getEnvironment_WithNonNullEnvironment_ShouldReturnDefensiveCopy() {
        // Given
        Map<String, String> originalEnvironment = new HashMap<>();
        originalEnvironment.put("JAVA_HOME", "/usr/lib/jvm/java-17");
        originalEnvironment.put("MAVEN_OPTS", "-Xmx1024m");
        JobExecutionRequest request = new JobExecutionRequest();
        request.setEnvironment(originalEnvironment);

        // When
        Map<String, String> result = request.getEnvironment();

        // Then
        assertThat(result).isNotSameAs(originalEnvironment);
        assertThat(result).hasSameSizeAs(originalEnvironment);
        assertThat(result).containsAllEntriesOf(originalEnvironment);
    }

    @Test
    void setEnvironment_WithNull_ShouldSetToNull() {
        // Given
        Map<String, String> environment = new HashMap<>();
        environment.put("JAVA_HOME", "/usr/lib/jvm/java-17");
        JobExecutionRequest request = new JobExecutionRequest();
        request.setEnvironment(environment);

        // When
        request.setEnvironment(null);

        // Then
        assertThat(request.getEnvironment()).isNull();
    }

    @Test
    void setEnvironment_WithNonNull_ShouldCreateDefensiveCopy() {
        // Given
        Map<String, String> originalEnvironment = new HashMap<>();
        originalEnvironment.put("JAVA_HOME", "/usr/lib/jvm/java-17");
        originalEnvironment.put("MAVEN_OPTS", "-Xmx1024m");
        JobExecutionRequest request = new JobExecutionRequest();

        // When
        request.setEnvironment(originalEnvironment);

        // Then
        assertThat(request.getEnvironment()).isNotSameAs(originalEnvironment);
        assertThat(request.getEnvironment()).hasSameSizeAs(originalEnvironment);
        assertThat(request.getEnvironment()).containsAllEntriesOf(originalEnvironment);
    }

    @Test
    void settersAndGetters_ShouldWorkCorrectly() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        String jobId = "job-123";
        String jobName = "test-job";
        String stage = "build";
        String image = "maven:3.8.5-openjdk-17";
        String workingDirectory = "/tmp/build";
        List<String> script = Arrays.asList("mvn clean", "mvn compile");
        List<String> needs = Arrays.asList("job-1", "job-2");
        Map<String, String> environment = new HashMap<>();
        environment.put("JAVA_HOME", "/usr/lib/jvm/java-17");

        // When
        request.setJobId(jobId);
        request.setJobName(jobName);
        request.setStage(stage);
        request.setImage(image);
        request.setWorkingDirectory(workingDirectory);
        request.setScript(script);
        request.setNeeds(needs);
        request.setEnvironment(environment);

        // Then
        assertThat(request.getJobId()).isEqualTo(jobId);
        assertThat(request.getJobName()).isEqualTo(jobName);
        assertThat(request.getStage()).isEqualTo(stage);
        assertThat(request.getImage()).isEqualTo(image);
        assertThat(request.getWorkingDirectory()).isEqualTo(workingDirectory);
        assertThat(request.getScript()).isNotSameAs(script);
        assertThat(request.getNeeds()).isNotSameAs(needs);
        assertThat(request.getEnvironment()).isNotSameAs(environment);
    }

    @Test
    void equals_WithSameObject_ShouldReturnTrue() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);

        // When & Then
        assertThat(request.equals(request)).isTrue();
    }

    @Test
    void equals_WithNull_ShouldReturnFalse() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);

        // When & Then
        assertThat(request.equals(null)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    void equals_WithDifferentClass_ShouldReturnFalse() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);
        String other = "not a JobExecutionRequest";

        // When & Then
        assertThat(request.equals(other)).isFalse();
    }

    @Test
    void equals_WithEqualObjects_ShouldReturnTrue() {
        // Given
        List<String> script = Arrays.asList("mvn clean", "mvn compile");
        List<String> needs = Arrays.asList("job-1");
        Map<String, String> environment = new HashMap<>();
        environment.put("JAVA_HOME", "/usr/lib/jvm/java-17");

        JobExecutionRequest request1 = new JobExecutionRequest();
        request1.setJobId("job-123");
        request1.setJobName("test-job");
        request1.setStage("build");
        request1.setImage("maven:3.8.5-openjdk-17");
        request1.setWorkingDirectory("/tmp/build");
        request1.setScript(script);
        request1.setNeeds(needs);
        request1.setEnvironment(environment);

        JobExecutionRequest request2 = new JobExecutionRequest();
        request2.setJobId("job-123");
        request2.setJobName("test-job");
        request2.setStage("build");
        request2.setImage("maven:3.8.5-openjdk-17");
        request2.setWorkingDirectory("/tmp/build");
        request2.setScript(script);
        request2.setNeeds(needs);
        request2.setEnvironment(environment);

        // When & Then
        assertThat(request1.equals(request2)).isTrue();
    }

    @Test
    void equals_WithDifferentJobId_ShouldReturnFalse() {
        // Given
        JobExecutionRequest request1 = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);
        request1.setJobId("job-1");

        JobExecutionRequest request2 = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);
        request2.setJobId("job-2");

        // When & Then
        assertThat(request1.equals(request2)).isFalse();
    }

    @Test
    void equals_WithDifferentJobName_ShouldReturnFalse() {
        // Given
        JobExecutionRequest request1 = new JobExecutionRequest("test-job-1", "build", "maven:3.8.5-openjdk-17", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("test-job-2", "build", "maven:3.8.5-openjdk-17", null, null);

        // When & Then
        assertThat(request1.equals(request2)).isFalse();
    }

    @Test
    void equals_WithDifferentScript_ShouldReturnFalse() {
        // Given
        JobExecutionRequest request1 = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", Arrays.asList("mvn clean"), null);
        JobExecutionRequest request2 = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", Arrays.asList("mvn compile"), null);

        // When & Then
        assertThat(request1.equals(request2)).isFalse();
    }

    @Test
    void hashCode_WithEqualObjects_ShouldReturnSameHashCode() {
        // Given
        JobExecutionRequest request1 = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("test-job", "build", "maven:3.8.5-openjdk-17", null, null);

        // When & Then
        assertThat(request1.hashCode()).isEqualTo(request2.hashCode());
    }

    @Test
    void hashCode_WithDifferentObjects_ShouldReturnDifferentHashCodes() {
        // Given
        JobExecutionRequest request1 = new JobExecutionRequest("test-job-1", "build", "maven:3.8.5-openjdk-17", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("test-job-2", "build", "maven:3.8.5-openjdk-17", null, null);

        // When & Then
        assertThat(request1.hashCode()).isNotEqualTo(request2.hashCode());
    }

    @Test
    void toString_ShouldContainAllFields() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("job-123");
        request.setJobName("test-job");
        request.setStage("build");
        request.setImage("maven:3.8.5-openjdk-17");
        request.setWorkingDirectory("/tmp/build");

        // When
        String result = request.toString();

        // Then
        assertThat(result).contains("job-123");
        assertThat(result).contains("test-job");
        assertThat(result).contains("build");
        assertThat(result).contains("maven:3.8.5-openjdk-17");
        assertThat(result).contains("/tmp/build");
    }
}
