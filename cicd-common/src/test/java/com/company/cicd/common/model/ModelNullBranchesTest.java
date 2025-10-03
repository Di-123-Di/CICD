package com.company.cicd.common.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

public class ModelNullBranchesTest {

    @Test
    void job_nullSetters_and_nullGetters_coverBranches() {
        Job job = new Job();

        job.setScript(null);
        job.setNeeds(null);

        assertThat(job.getScript()).isNull();
        assertThat(job.getNeeds()).isNull();

        // Also ensure defensive copy for non-null lists
        job.setScript(Arrays.asList("a"));
        assertThat(job.getScript()).containsExactly("a");
        job.getScript().add("b");
        assertThat(job.getScript()).containsExactly("a");
    }

    @Test
    void stage_nullSetters_and_isEmpty_branches() {
        Stage st = new Stage();

        // null jobs
        st.setJobs(null);
        assertThat(st.getJobs()).isNull();
        assertThat(st.isEmpty()).isTrue();

        // empty jobs
        st.setJobs(Arrays.asList());
        assertThat(st.getJobs()).isEmpty();
        assertThat(st.isEmpty()).isTrue();

        // non-empty jobs
        st.setJobs(Arrays.asList(new Job()));
        assertThat(st.isEmpty()).isFalse();

    }

    @Test
    void stage_constructor_and_getters_setters() {
        // Test constructor with null jobs
        Stage st1 = new Stage("test", null);
        assertThat(st1.getName()).isEqualTo("test");
        assertThat(st1.getJobs()).isNull();
        assertThat(st1.isEmpty()).isTrue();

        // Test constructor with non-null jobs
        Job job = new Job();
        Stage st2 = new Stage("test2", Arrays.asList(job));
        assertThat(st2.getName()).isEqualTo("test2");
        assertThat(st2.getJobs()).hasSize(1);
        assertThat(st2.isEmpty()).isFalse();

        // Test defensive copy in getJobs
        st2.getJobs().add(new Job());
        assertThat(st2.getJobs()).hasSize(1); // Should not be modified

        // Test defensive copy in setJobs
        st2.setJobs(Arrays.asList(new Job(), new Job()));
        assertThat(st2.getJobs()).hasSize(2);
    }

    @Test
    void stage_name_setters() {
        Stage st = new Stage();

        // Test name setter/getter
        st.setName("build-stage");
        assertThat(st.getName()).isEqualTo("build-stage");

        // Test null values
        st.setName(null);
        assertThat(st.getName()).isNull();
    }

    @Test
    void stage_toString_and_equals_hashCode() {
        Stage st1 = new Stage("test", Arrays.asList(new Job()));

        // Test toString
        String toString = st1.toString();
        assertThat(toString).contains("Stage{");
        assertThat(toString).contains("name='test'");

        // Test equals with same object
        assertThat(st1.equals(st1)).isTrue();

        // Test equals with null
        assertThat(st1.equals(null)).isFalse();

        // Test equals with different class
        assertThat(st1.equals("not a stage")).isFalse();

        // Test equals with different stage
        Stage st2 = new Stage("different", Arrays.asList(new Job()));
        assertThat(st1.equals(st2)).isFalse();

        // Test equals with same values
        Stage st3 = new Stage("test", Arrays.asList(new Job()));
        assertThat(st1.equals(st3)).isTrue();

        // Test hashCode consistency
        assertThat(st1.hashCode()).isEqualTo(st3.hashCode());
    }

    @Test
    void pipelineConfiguration_nullMapsAndStages() {
        PipelineConfiguration cfg = new PipelineConfiguration();

        // Stages null
        cfg.setStages(null);
        assertThat(cfg.getStages()).isNull();


        // Default config null
        cfg.setDefaultConfig(null);
        assertThat(cfg.getDefaultConfig()).isNull();
    }

}


