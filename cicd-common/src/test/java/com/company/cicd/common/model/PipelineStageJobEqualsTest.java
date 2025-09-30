package com.company.cicd.common.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

public class PipelineStageJobEqualsTest {

    @Test
    void equals_hashcode_pipeline_stage_job() {
        Job j1 = new Job("a", "s", Arrays.asList("echo"));
        Stage st1 = new Stage("s", Arrays.asList(j1));
        PipelineConfiguration p1 = new PipelineConfiguration(Arrays.asList(st1));
        p1.setVariables(new HashMap<>());
        p1.setDefaultConfig(new HashMap<>());

        Job j2 = new Job("a", "s", Arrays.asList("echo"));
        Stage st2 = new Stage("s", Arrays.asList(j2));
        PipelineConfiguration p2 = new PipelineConfiguration(Arrays.asList(st2));
        p2.setVariables(new HashMap<>());
        p2.setDefaultConfig(new HashMap<>());

        assertThat(p1).isEqualTo(p2);
        assertThat(p1.hashCode()).isEqualTo(p2.hashCode());

        assertThat(st1).isEqualTo(st2);
        assertThat(st1.hashCode()).isEqualTo(st2.hashCode());

        assertThat(j1).isEqualTo(j2);
        assertThat(j1.hashCode()).isEqualTo(j2.hashCode());
    }
}


