package com.company.cicd.common.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Job artifacts field.
 */
class JobArtifactsTest {

    @Test
    void job_withArtifacts_roundTrip() throws Exception {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        List<String> artifacts = Arrays.asList("build/app.jar", "build/reports/*.html");
        job.setArtifacts(artifacts);

        String yaml = mapper.writeValueAsString(job);
        Job read = mapper.readValue(yaml, Job.class);

        assertThat(read.getName()).isEqualTo("test");
        assertThat(read.getArtifacts()).isNotNull();
        assertThat(read.getArtifacts()).containsExactly("build/app.jar", "build/reports/*.html");
    }

    @Test
    void job_withoutArtifacts_returnsNull() {
        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        assertThat(job.getArtifacts()).isNull();
    }

    @Test
    void job_setArtifacts_createsDefensiveCopy() {
        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        List<String> original = new ArrayList<>(Arrays.asList("build/app.jar"));
        job.setArtifacts(original);

        List<String> retrieved = job.getArtifacts();
        assertThat(retrieved).isNotSameAs(original);
        assertThat(retrieved).containsExactlyElementsOf(original);

        // Modify original list - should not affect job's artifacts
        original.add("build/test.jar");
        assertThat(job.getArtifacts()).containsExactly("build/app.jar");
    }

    @Test
    void job_getArtifacts_returnsDefensiveCopy() {
        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        job.setArtifacts(Arrays.asList("build/app.jar"));

        List<String> retrieved1 = job.getArtifacts();
        List<String> retrieved2 = job.getArtifacts();

        assertThat(retrieved1).isNotSameAs(retrieved2);
        assertThat(retrieved1).containsExactlyElementsOf(retrieved2);

        // Modify retrieved list - should not affect job's artifacts
        retrieved1.add("build/test.jar");
        assertThat(job.getArtifacts()).containsExactly("build/app.jar");
    }

    @Test
    void job_equals_includesArtifacts() {
        Job job1 = new Job("test", "build", Arrays.asList("echo hello"));
        job1.setArtifacts(Arrays.asList("build/app.jar"));

        Job job2 = new Job("test", "build", Arrays.asList("echo hello"));
        job2.setArtifacts(Arrays.asList("build/app.jar"));

        Job job3 = new Job("test", "build", Arrays.asList("echo hello"));
        job3.setArtifacts(Arrays.asList("build/other.jar"));

        assertThat(job1).isEqualTo(job2);
        assertThat(job1).isNotEqualTo(job3);
    }

    @Test
    void job_hashCode_includesArtifacts() {
        Job job1 = new Job("test", "build", Arrays.asList("echo hello"));
        job1.setArtifacts(Arrays.asList("build/app.jar"));

        Job job2 = new Job("test", "build", Arrays.asList("echo hello"));
        job2.setArtifacts(Arrays.asList("build/app.jar"));

        assertThat(job1.hashCode()).isEqualTo(job2.hashCode());
    }

    @Test
    void job_toString_includesArtifacts() {
        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        job.setArtifacts(Arrays.asList("build/app.jar", "build/reports/*.html"));

        String toString = job.toString();
        assertThat(toString).contains("artifacts");
        assertThat(toString).contains("build/app.jar");
    }
}

