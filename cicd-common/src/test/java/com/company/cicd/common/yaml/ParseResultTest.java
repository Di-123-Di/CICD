package com.company.cicd.common.yaml;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ParseResultTest {

    @Test
    void success_case_getters_and_toString() {
        ParseResult<String> pr = new ParseResult<>("ok");
        assertThat(pr.isSuccess()).isTrue();
        assertThat(pr.isFailure()).isFalse();
        assertThat(pr.getResult()).isEqualTo("ok");
        assertThat(pr.getResultOrThrow()).isEqualTo("ok");
        assertThat(pr.toString()).contains("success=true");
    }

    @Test
    void failure_case_getters_and_exception() {
        ParseResult<String> pr = new ParseResult<>();
        assertThat(pr.isSuccess()).isFalse();
        assertThat(pr.isFailure()).isTrue();
        assertThat(pr.getResult()).isNull();
        assertThatThrownBy(pr::getResultOrThrow).isInstanceOf(IllegalStateException.class);
        assertThat(pr.toString()).contains("success=false");
    }
}


