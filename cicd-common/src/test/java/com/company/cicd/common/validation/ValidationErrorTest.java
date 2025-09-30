package com.company.cicd.common.validation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class ValidationErrorTest {

    @Test
    void getters_and_format_and_equals_hashCode() {
        ValidationError e1 = new ValidationError("f.yaml", 10, 5, "oops", ValidationError.ErrorType.YAML_PARSE_ERROR);
        ValidationError e2 = new ValidationError("f.yaml", 10, 5, "oops", ValidationError.ErrorType.YAML_PARSE_ERROR);

        assertThat(e1.getFilename()).isEqualTo("f.yaml");
        assertThat(e1.getLine()).isEqualTo(10);
        assertThat(e1.getColumn()).isEqualTo(5);
        assertThat(e1.getMessage()).isEqualTo("oops");
        assertThat(e1.getType()).isEqualTo(ValidationError.ErrorType.YAML_PARSE_ERROR);

        assertThat(e1.format()).isEqualTo("f.yaml:10:5: oops");
        assertThat(e1.toString()).isEqualTo("f.yaml:10:5: oops");

        assertThat(e1).isEqualTo(e2);
        assertThat(e1.hashCode()).isEqualTo(e2.hashCode());
    }
}


