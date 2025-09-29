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
    void stage_only_and_except_branches() {
        Stage st = new Stage();

        // Test setOnly with null
        st.setOnly(null);
        assertThat(st.getOnly()).isNull();

        // Test setOnly with non-null list
        st.setOnly(Arrays.asList("main", "develop"));
        assertThat(st.getOnly()).containsExactly("main", "develop");
        
        // Test defensive copy in getOnly
        st.getOnly().add("feature");
        assertThat(st.getOnly()).containsExactly("main", "develop"); // Should not be modified

        // Test setExcept with null
        st.setExcept(null);
        assertThat(st.getExcept()).isNull();

        // Test setExcept with non-null list
        st.setExcept(Arrays.asList("dev", "test"));
        assertThat(st.getExcept()).containsExactly("dev", "test");
        
        // Test defensive copy in getExcept
        st.getExcept().add("staging");
        assertThat(st.getExcept()).containsExactly("dev", "test"); // Should not be modified
    }

    @Test
    void stage_when_and_name_setters() {
        Stage st = new Stage();

        // Test name setter/getter
        st.setName("build-stage");
        assertThat(st.getName()).isEqualTo("build-stage");

        // Test when setter/getter
        st.setWhen("manual");
        assertThat(st.getWhen()).isEqualTo("manual");

        // Test null values
        st.setName(null);
        st.setWhen(null);
        assertThat(st.getName()).isNull();
        assertThat(st.getWhen()).isNull();
    }

    @Test
    void stage_toString_and_equals_hashCode() {
        Stage st1 = new Stage("test", Arrays.asList(new Job()));
        st1.setWhen("manual");
        st1.setOnly(Arrays.asList("main"));
        st1.setExcept(Arrays.asList("dev"));

        // Test toString
        String toString = st1.toString();
        assertThat(toString).contains("Stage{");
        assertThat(toString).contains("name='test'");
        assertThat(toString).contains("when='manual'");
        assertThat(toString).contains("only=[main]");
        assertThat(toString).contains("except=[dev]");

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
        st3.setWhen("manual");
        st3.setOnly(Arrays.asList("main"));
        st3.setExcept(Arrays.asList("dev"));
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


