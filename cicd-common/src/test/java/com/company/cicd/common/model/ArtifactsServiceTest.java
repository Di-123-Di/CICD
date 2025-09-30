package com.company.cicd.common.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

public class ArtifactsServiceTest {

    @Test
    void artifacts_gettersSetters_and_equals() {
        Artifacts a = new Artifacts();
        a.setPaths(Arrays.asList("a", "b"));
        a.setExclude(Arrays.asList("x"));
        a.setExpireIn("1 day");
        a.setName("bundle");
        a.setUntracked(Boolean.TRUE);
        a.setWhen("on_success");

        assertThat(a.getPaths()).containsExactly("a", "b");
        assertThat(a.getExclude()).containsExactly("x");
        assertThat(a.getExpireIn()).isEqualTo("1 day");
        assertThat(a.getName()).isEqualTo("bundle");
        assertThat(a.getUntracked()).isTrue();
        assertThat(a.getWhen()).isEqualTo("on_success");

        Artifacts copy = new Artifacts();
        copy.setPaths(a.getPaths());
        copy.setExclude(a.getExclude());
        copy.setExpireIn(a.getExpireIn());
        copy.setName(a.getName());
        copy.setUntracked(a.getUntracked());
        copy.setWhen(a.getWhen());

        assertThat(a).isEqualTo(copy);
        assertThat(a.hashCode()).isEqualTo(copy.hashCode());
    }

    @Test
    void service_gettersSetters_and_equals() {
        Service s = new Service();
        s.setName("db");
        s.setAlias("postgres");
        s.setImage("postgres:15");
        s.setCommand("postgres -c shared_buffers=256MB");
        s.setVariables(new HashMap<>());
        s.setPorts("5432:5432");

        assertThat(s.getName()).isEqualTo("db");
        assertThat(s.getAlias()).isEqualTo("postgres");
        assertThat(s.getImage()).isEqualTo("postgres:15");
        assertThat(s.getCommand()).contains("shared_buffers");
        assertThat(s.getVariables()).isNotNull();
        assertThat(s.getPorts()).isEqualTo("5432:5432");

        Service copy = new Service();
        copy.setName(s.getName());
        copy.setAlias(s.getAlias());
        copy.setImage(s.getImage());
        copy.setCommand(s.getCommand());
        copy.setVariables(s.getVariables());
        copy.setPorts(s.getPorts());

        assertThat(s).isEqualTo(copy);
        assertThat(s.hashCode()).isEqualTo(copy.hashCode());
    }
}


