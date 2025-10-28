package com.company.cicd.common.validation;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class ValidationResultTest {

    @Test
    void constructor_successWithResult() {
        ValidationResult<String> vr = new ValidationResult<>("ok");
        assertThat(vr.isValid()).isTrue();
        assertThat(vr.isInvalid()).isFalse();
        assertThat(vr.getResult()).isEqualTo("ok");
        assertThat(vr.hasErrors()).isFalse();
        assertThat(vr.getErrorCount()).isZero();
    }

    @Test
    void constructor_failureWithSingleError() {
        ValidationError err = new ValidationError("f.yaml", 1, 2, "msg", ValidationError.ErrorType.INVALID_VALUE);
        ValidationResult<Void> vr = new ValidationResult<>(err);
        assertThat(vr.isValid()).isFalse();
        assertThat(vr.isInvalid()).isTrue();
        assertThat(vr.getResult()).isNull();
        assertThat(vr.hasErrors()).isTrue();
        assertThat(vr.getErrors()).containsExactly(err);
        assertThat(vr.getErrorCount()).isEqualTo(1);
    }

    @Test
    void constructor_withValidFlagAndErrorsCopiesList() {
        ValidationError e1 = new ValidationError("a", 1, 1, "m1", ValidationError.ErrorType.INVALID_VALUE);
        List<ValidationError> list = Arrays.<ValidationError>asList(e1);
        ValidationResult<Void> vr = new ValidationResult<>(false, list);
        list.set(0, new ValidationError("b", 2, 2, "m2", ValidationError.ErrorType.INVALID_VALUE));
        assertThat(vr.getErrors()).containsExactly(e1);
    }

    @Test
    void addError_and_addErrors_work() {
        ValidationResult<Void> vr = new ValidationResult<>();
        assertThat(vr.isValid()).isTrue();
        assertThat(vr.hasErrors()).isFalse();

        ValidationError e1 = new ValidationError("f", 1, 1, "m", ValidationError.ErrorType.INVALID_VALUE);
        vr.addError(e1);
        assertThat(vr.hasErrors()).isTrue();
        assertThat(vr.getErrors()).containsExactly(e1);

        ValidationError e2 = new ValidationError("f2", 2, 2, "m2", ValidationError.ErrorType.INVALID_VALUE);
        vr.addErrors(Collections.singletonList(e2));
        assertThat(vr.getErrors()).containsExactly(e1, e2);
    }

    @Test
    void combine_mergesValidityAndErrors() {
        ValidationError e1 = new ValidationError("f", 1, 1, "m1", ValidationError.ErrorType.INVALID_VALUE);
        ValidationError e2 = new ValidationError("f", 2, 2, "m2", ValidationError.ErrorType.INVALID_VALUE);

        ValidationResult<Void> a = new ValidationResult<>(false, Collections.singletonList(e1));
        ValidationResult<Void> b = new ValidationResult<>(true, Collections.singletonList(e2));

        ValidationResult<Void> merged = a.combine(b);
        assertThat(merged.isValid()).isFalse();
        assertThat(merged.getErrors()).containsExactlyInAnyOrder(e1, e2);
    }

    @Test
    void formatErrors_returnsJoinedLinesOrEmpty() {
        ValidationResult<Void> empty = new ValidationResult<>();
        assertThat(empty.formatErrors()).isEmpty();

        ValidationError e1 = new ValidationError("f", 1, 1, "m1", ValidationError.ErrorType.INVALID_VALUE);
        ValidationError e2 = new ValidationError("f", 2, 3, "m2", ValidationError.ErrorType.DUPLICATE_NAME);
        ValidationResult<Void> vr = new ValidationResult<>(false, Arrays.<ValidationError>asList(e1, e2));
        String s = vr.formatErrors();
        assertThat(s).contains("f:1:1: m1");
        assertThat(s).contains("f:2:3: m2");
    }

    // Branch coverage tests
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


