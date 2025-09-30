package com.company.cicd.common.model;

import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

public class VariablesDefensiveCopyTest {

    @Test
    void pipelineConfiguration_variables_defaultConfig_defensiveCopy() {
        PipelineConfiguration cfg = new PipelineConfiguration();
        HashMap<String, String> vars = new HashMap<>();
        vars.put("k", "v");
        cfg.setVariables(vars);
        cfg.setDefaultConfig(new HashMap<>());

        // Mutate incoming map after set
        vars.put("k2", "v2");
        assertThat(cfg.getVariables()).doesNotContainKey("k2");

        // Mutate returned map from getter
        cfg.getVariables().put("x", "y");
        assertThat(cfg.getVariables()).doesNotContainKey("x");
    }
}


