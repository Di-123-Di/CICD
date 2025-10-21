package com.company.cicd.database.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for ExecutionStatus enum.
 */
public class ExecutionStatusTest {

    @Test
    void testEnumValues() {
        ExecutionStatus[] values = ExecutionStatus.values();

        assertThat(values).hasSize(4);
        assertThat(values).containsExactly(
                ExecutionStatus.PENDING,
                ExecutionStatus.RUNNING,
                ExecutionStatus.SUCCESS,
                ExecutionStatus.FAILED);
    }

    @Test
    void testValueOf() {
        assertThat(ExecutionStatus.valueOf("PENDING")).isEqualTo(ExecutionStatus.PENDING);
        assertThat(ExecutionStatus.valueOf("RUNNING")).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(ExecutionStatus.valueOf("SUCCESS")).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(ExecutionStatus.valueOf("FAILED")).isEqualTo(ExecutionStatus.FAILED);
    }

    @Test
    void testValueOfWithInvalidValue() {
        assertThatThrownBy(() -> ExecutionStatus.valueOf("INVALID"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void testValueOfWithNull() {
        assertThatThrownBy(() -> ExecutionStatus.valueOf(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testEnumToString() {
        assertThat(ExecutionStatus.PENDING.toString()).isEqualTo("PENDING");
        assertThat(ExecutionStatus.RUNNING.toString()).isEqualTo("RUNNING");
        assertThat(ExecutionStatus.SUCCESS.toString()).isEqualTo("SUCCESS");
        assertThat(ExecutionStatus.FAILED.toString()).isEqualTo("FAILED");
    }

    @Test
    void testEnumOrdinal() {
        assertThat(ExecutionStatus.PENDING.ordinal()).isEqualTo(0);
        assertThat(ExecutionStatus.RUNNING.ordinal()).isEqualTo(1);
        assertThat(ExecutionStatus.SUCCESS.ordinal()).isEqualTo(2);
        assertThat(ExecutionStatus.FAILED.ordinal()).isEqualTo(3);
    }

    @Test
    void testEnumEquality() {
        assertThat(ExecutionStatus.PENDING).isEqualTo(ExecutionStatus.PENDING);
        assertThat(ExecutionStatus.RUNNING).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(ExecutionStatus.SUCCESS).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(ExecutionStatus.FAILED).isEqualTo(ExecutionStatus.FAILED);

        assertThat(ExecutionStatus.PENDING).isNotEqualTo(ExecutionStatus.RUNNING);
        assertThat(ExecutionStatus.SUCCESS).isNotEqualTo(ExecutionStatus.FAILED);
    }

    @Test
    void testEnumHashCode() {
        assertThat(ExecutionStatus.PENDING.hashCode()).isEqualTo(ExecutionStatus.PENDING.hashCode());
        assertThat(ExecutionStatus.RUNNING.hashCode()).isEqualTo(ExecutionStatus.RUNNING.hashCode());
        assertThat(ExecutionStatus.SUCCESS.hashCode()).isEqualTo(ExecutionStatus.SUCCESS.hashCode());
        assertThat(ExecutionStatus.FAILED.hashCode()).isEqualTo(ExecutionStatus.FAILED.hashCode());
    }

    @Test
    void testEnumName() {
        assertThat(ExecutionStatus.PENDING.name()).isEqualTo("PENDING");
        assertThat(ExecutionStatus.RUNNING.name()).isEqualTo("RUNNING");
        assertThat(ExecutionStatus.SUCCESS.name()).isEqualTo("SUCCESS");
        assertThat(ExecutionStatus.FAILED.name()).isEqualTo("FAILED");
    }

    @Test
    void testEnumDeclaringClass() {
        assertThat(ExecutionStatus.PENDING.getDeclaringClass()).isEqualTo(ExecutionStatus.class);
        assertThat(ExecutionStatus.RUNNING.getDeclaringClass()).isEqualTo(ExecutionStatus.class);
        assertThat(ExecutionStatus.SUCCESS.getDeclaringClass()).isEqualTo(ExecutionStatus.class);
        assertThat(ExecutionStatus.FAILED.getDeclaringClass()).isEqualTo(ExecutionStatus.class);
    }
}
