package com.company.cicd.common.validation;

import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

public class ValidationResultBranchesTest {

    @Test
    void addError_null_isIgnored() {
        ValidationResult<Void> vr = new ValidationResult<>();
        vr.addError(null);
        assertThat(vr.hasErrors()).isFalse();
    }

    @Test
    void addErrors_null_isIgnored() {
        ValidationResult<Void> vr = new ValidationResult<>();
        vr.addErrors(null);
        assertThat(vr.hasErrors()).isFalse();
    }

    @Test
    void combine_withNull_returnsThis() {
        ValidationResult<Void> base = new ValidationResult<>();
        ValidationResult<Void> combined = base.combine(null);
        assertThat(combined).isSameAs(base);
    }

    @Test
    void combine_true_true_staysValid() {
        ValidationResult<Void> a = new ValidationResult<>();
        ValidationResult<Void> b = new ValidationResult<>();
        ValidationResult<Void> merged = a.combine(b);
        assertThat(merged.isValid()).isTrue();
        assertThat(merged.hasErrors()).isFalse();
    }
}


