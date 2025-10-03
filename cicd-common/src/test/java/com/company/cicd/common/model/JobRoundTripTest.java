package com.company.cicd.common.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

public class JobRoundTripTest {

    @Test
    void job_roundTrip_includesScripts() throws Exception {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

        Job job = new Job("test", "build", Arrays.asList("echo hello"));
        job.setNeeds(Arrays.asList("setup"));

        String yaml = mapper.writeValueAsString(job);
        Job read = mapper.readValue(yaml, Job.class);

        assertThat(read.getName()).isEqualTo("test");
        assertThat(read.getScript()).containsExactly("echo hello");
        assertThat(read.getNeeds()).containsExactly("setup");
    }
}


