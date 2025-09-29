package com.company.cicd.common.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

public class JobRoundTripTest {

    @Test
    void job_roundTrip_includesArtifactsServicesAndScripts() throws Exception {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        job.setBeforeScript(Arrays.asList("prep"));
        job.setAfterScript(Arrays.asList("cleanup"));
        job.setNeeds(Arrays.asList("setup"));

        Artifacts artifacts = new Artifacts(Arrays.asList("target/*.jar"));
        artifacts.setExclude(Arrays.asList("*.tmp"));
        artifacts.setExpireIn("1 day");
        artifacts.setName("bundle");
        job.setArtifacts(artifacts);

        Service service = new Service("db", "postgres:15");
        job.setServices(Arrays.asList(service));

        String yaml = mapper.writeValueAsString(job);
        Job read = mapper.readValue(yaml, Job.class);

        assertThat(read.getName()).isEqualTo("test");
        assertThat(read.getScript()).containsExactly("echo hello");
        assertThat(read.getBeforeScript()).containsExactly("prep");
        assertThat(read.getAfterScript()).containsExactly("cleanup");
        assertThat(read.getNeeds()).containsExactly("setup");
        assertThat(read.getArtifacts()).isNotNull();
        assertThat(read.getArtifacts().getPaths()).contains("target/*.jar");
        assertThat(read.getServices()).hasSize(1);
    }
}


