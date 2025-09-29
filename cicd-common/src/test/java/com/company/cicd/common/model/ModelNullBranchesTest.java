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
        job.setOnly(null);
        job.setExcept(null);
        job.setVariables(null);
        job.setArtifacts(null);
        job.setServices(null);
        job.setBeforeScript(null);
        job.setAfterScript(null);

        assertThat(job.getScript()).isNull();
        assertThat(job.getNeeds()).isNull();
        assertThat(job.getOnly()).isNull();
        assertThat(job.getExcept()).isNull();
        assertThat(job.getVariables()).isNull();
        assertThat(job.getArtifacts()).isNull();
        assertThat(job.getServices()).isNull();
        assertThat(job.getBeforeScript()).isNull();
        assertThat(job.getAfterScript()).isNull();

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

        // null lists
        st.setOnly(null);
        st.setExcept(null);
        assertThat(st.getOnly()).isNull();
        assertThat(st.getExcept()).isNull();
    }

    @Test
    void pipelineConfiguration_nullMapsAndStages() {
        PipelineConfiguration cfg = new PipelineConfiguration();

        // Stages null
        cfg.setStages(null);
        assertThat(cfg.getStages()).isNull();

        // Variables null
        cfg.setVariables(null);
        assertThat(cfg.getVariables()).isNull();

        // Default config null
        cfg.setDefaultConfig(null);
        assertThat(cfg.getDefaultConfig()).isNull();
    }

    @Test
    void artifacts_nullListsAndFields() {
        Artifacts a = new Artifacts();
        a.setPaths(null);
        a.setExclude(null);
        a.setExpireIn(null);
        a.setName(null);
        a.setUntracked(null);
        a.setWhen(null);

        assertThat(a.getPaths()).isNull();
        assertThat(a.getExclude()).isNull();
        assertThat(a.getExpireIn()).isNull();
        assertThat(a.getName()).isNull();
        assertThat(a.getUntracked()).isNull();
        assertThat(a.getWhen()).isNull();
    }

    @Test
    void service_nullMapsAndFields() {
        Service s = new Service();
        s.setVariables(null);
        s.setPorts(null);
        s.setCommand(null);
        s.setAlias(null);
        s.setName(null);
        s.setImage(null);

        assertThat(s.getVariables()).isNull();
        assertThat(s.getPorts()).isNull();
        assertThat(s.getCommand()).isNull();
        assertThat(s.getAlias()).isNull();
        assertThat(s.getName()).isNull();
        assertThat(s.getImage()).isNull();
    }
}


