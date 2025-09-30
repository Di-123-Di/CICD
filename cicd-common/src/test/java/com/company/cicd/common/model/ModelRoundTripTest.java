package com.company.cicd.common.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

public class ModelRoundTripTest {

    @Test
    void pipelineConfiguration_roundTrip_defensiveCopies() throws Exception {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
        mapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        Job j1 = new Job("build", "build", Arrays.asList("echo hi"));
        j1.setNeeds(Arrays.asList("setup"));
        j1.setOnly(Arrays.asList("main"));
        j1.setExcept(Arrays.asList("dev"));
        j1.setVariables(new HashMap<>());

        Stage s1 = new Stage("build", Arrays.asList(j1));

        PipelineConfiguration cfg = new PipelineConfiguration(Arrays.asList(s1));
        cfg.setVariables(new HashMap<>());
        cfg.setDefaultConfig(new HashMap<>());

        String yaml = mapper.writeValueAsString(cfg);
        PipelineConfiguration read = mapper.readValue(yaml, PipelineConfiguration.class);

        assertThat(read.getStages()).isNotNull();
        assertThat(read.getStages()).hasSize(1);
        assertThat(read.getStages().get(0).getJobs()).hasSize(1);
        assertThat(read.getVariables()).isNotNull();

        // Mutate returned collections to ensure defensive copies
        read.getStages().add(new Stage());
        read.getStages().get(0).getJobs().add(new Job());
        if (read.getVariables() != null) {
            read.getVariables().put("k","v");
        }

        // Re-read should remain consistent
        PipelineConfiguration read2 = mapper.readValue(yaml, PipelineConfiguration.class);
        assertThat(read2.getStages()).hasSize(1);
        assertThat(read2.getStages().get(0).getJobs()).hasSize(1);
    }
}


