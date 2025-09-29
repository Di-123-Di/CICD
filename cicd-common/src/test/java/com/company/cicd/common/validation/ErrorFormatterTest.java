package com.company.cicd.common.validation;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

public class ErrorFormatterTest {

    @Test
    void format_singleAndList_andEmptyCases() {
        ValidationError e = new ValidationError("f", 1, 2, "m", ValidationError.ErrorType.INVALID_VALUE);
        assertThat(ErrorFormatter.format(e)).isEqualTo("f:1:2: m");
        assertThat(ErrorFormatter.format((ValidationError) null)).isEqualTo("");

        assertThat(ErrorFormatter.format(Collections.emptyList())).isEqualTo("");
        assertThat(ErrorFormatter.format(Arrays.asList(e, e))).isEqualTo("f:1:2: m\nf:1:2: m");
    }

    @Test
    void format_helpers_specificMessages() {
        assertThat(ErrorFormatter.formatTypeMismatch("f", 2, 3, "stages", "array", "true"))
            .contains("wrong type").contains("stages").contains("array").contains("true");

        assertThat(ErrorFormatter.formatCycleDetected("f", 1, 1, Arrays.asList("A", "B")))
            .contains("A -> B");
        assertThat(ErrorFormatter.formatCycleDetected("f", 1, 1, Collections.emptyList()))
            .contains("cycle detected");

        assertThat(ErrorFormatter.formatMissingReference("f", 3, 4, "job1", "missing"))
            .contains("job `job1` references non-existent job `missing`");

        assertThat(ErrorFormatter.formatDuplicateName("f", 5, 6, "job", "build"))
            .contains("duplicate job name `build`");

        assertThat(ErrorFormatter.formatMissingField("f", 7, 8, "name", "stage"))
            .contains("missing required field `name` in stage");

        assertThat(ErrorFormatter.formatYamlParseError("f", 9, 10, "bad token"))
            .contains("YAML parse error: bad token");
    }
}


