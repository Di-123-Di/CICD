package com.company.cicd.jobexecutor.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for JobStatus enum.
 * Tests all enum values and their string representations to achieve 100% coverage.
 */
class JobStatusTest {

    @Test
    void testEnumValues() {
        // Test that all enum values exist
        assertThat(JobStatus.values()).hasSize(5);
        assertThat(JobStatus.values()).containsExactly(
            JobStatus.PENDING,
            JobStatus.RUNNING,
            JobStatus.SUCCESS,
            JobStatus.FAILED,
            JobStatus.SKIPPED
        );
    }

    @Test
    void testEnumValueOf() {
        // Test valueOf method for each enum value
        assertThat(JobStatus.valueOf("PENDING")).isEqualTo(JobStatus.PENDING);
        assertThat(JobStatus.valueOf("RUNNING")).isEqualTo(JobStatus.RUNNING);
        assertThat(JobStatus.valueOf("SUCCESS")).isEqualTo(JobStatus.SUCCESS);
        assertThat(JobStatus.valueOf("FAILED")).isEqualTo(JobStatus.FAILED);
        assertThat(JobStatus.valueOf("SKIPPED")).isEqualTo(JobStatus.SKIPPED);
    }

    @Test
    void testEnumOrdinal() {
        // Test ordinal values
        assertThat(JobStatus.PENDING.ordinal()).isEqualTo(0);
        assertThat(JobStatus.RUNNING.ordinal()).isEqualTo(1);
        assertThat(JobStatus.SUCCESS.ordinal()).isEqualTo(2);
        assertThat(JobStatus.FAILED.ordinal()).isEqualTo(3);
        assertThat(JobStatus.SKIPPED.ordinal()).isEqualTo(4);
    }

    @Test
    void testEnumName() {
        // Test name method
        assertThat(JobStatus.PENDING.name()).isEqualTo("PENDING");
        assertThat(JobStatus.RUNNING.name()).isEqualTo("RUNNING");
        assertThat(JobStatus.SUCCESS.name()).isEqualTo("SUCCESS");
        assertThat(JobStatus.FAILED.name()).isEqualTo("FAILED");
        assertThat(JobStatus.SKIPPED.name()).isEqualTo("SKIPPED");
    }

    @Test
    void testEnumToString() {
        // Test toString method (should be same as name for enums)
        assertThat(JobStatus.PENDING.toString()).isEqualTo("PENDING");
        assertThat(JobStatus.RUNNING.toString()).isEqualTo("RUNNING");
        assertThat(JobStatus.SUCCESS.toString()).isEqualTo("SUCCESS");
        assertThat(JobStatus.FAILED.toString()).isEqualTo("FAILED");
        assertThat(JobStatus.SKIPPED.toString()).isEqualTo("SKIPPED");
    }

    @Test
    void testEnumEquality() {
        // Test equality between enum values
        assertThat(JobStatus.PENDING).isEqualTo(JobStatus.PENDING);
        assertThat(JobStatus.RUNNING).isEqualTo(JobStatus.RUNNING);
        assertThat(JobStatus.SUCCESS).isEqualTo(JobStatus.SUCCESS);
        assertThat(JobStatus.FAILED).isEqualTo(JobStatus.FAILED);
        assertThat(JobStatus.SKIPPED).isEqualTo(JobStatus.SKIPPED);
        
        // Test inequality
        assertThat(JobStatus.PENDING).isNotEqualTo(JobStatus.RUNNING);
        assertThat(JobStatus.RUNNING).isNotEqualTo(JobStatus.SUCCESS);
        assertThat(JobStatus.SUCCESS).isNotEqualTo(JobStatus.FAILED);
        assertThat(JobStatus.FAILED).isNotEqualTo(JobStatus.SKIPPED);
    }

    @Test
    void testEnumHashCode() {
        // Test hashCode consistency
        assertThat(JobStatus.PENDING.hashCode()).isEqualTo(JobStatus.PENDING.hashCode());
        assertThat(JobStatus.RUNNING.hashCode()).isEqualTo(JobStatus.RUNNING.hashCode());
        assertThat(JobStatus.SUCCESS.hashCode()).isEqualTo(JobStatus.SUCCESS.hashCode());
        assertThat(JobStatus.FAILED.hashCode()).isEqualTo(JobStatus.FAILED.hashCode());
        assertThat(JobStatus.SKIPPED.hashCode()).isEqualTo(JobStatus.SKIPPED.hashCode());
    }

    @Test
    void testEnumCompareTo() {
        // Test compareTo method (based on ordinal)
        assertThat(JobStatus.PENDING.compareTo(JobStatus.PENDING)).isEqualTo(0);
        assertThat(JobStatus.PENDING.compareTo(JobStatus.RUNNING)).isLessThan(0);
        assertThat(JobStatus.RUNNING.compareTo(JobStatus.PENDING)).isGreaterThan(0);
        assertThat(JobStatus.SUCCESS.compareTo(JobStatus.FAILED)).isLessThan(0);
        assertThat(JobStatus.FAILED.compareTo(JobStatus.SUCCESS)).isGreaterThan(0);
    }

    @Test
    void testEnumGetDeclaringClass() {
        // Test getDeclaringClass method
        assertThat(JobStatus.PENDING.getDeclaringClass()).isEqualTo(JobStatus.class);
        assertThat(JobStatus.RUNNING.getDeclaringClass()).isEqualTo(JobStatus.class);
        assertThat(JobStatus.SUCCESS.getDeclaringClass()).isEqualTo(JobStatus.class);
        assertThat(JobStatus.FAILED.getDeclaringClass()).isEqualTo(JobStatus.class);
        assertThat(JobStatus.SKIPPED.getDeclaringClass()).isEqualTo(JobStatus.class);
    }

    @Test
    void testEnumValueOfWithInvalidName() {
        // Test valueOf with invalid name should throw exception
        assertThatThrownBy(() -> JobStatus.valueOf("INVALID"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("No enum constant");
    }

    @Test
    void testEnumValueOfWithNull() {
        // Test valueOf with null should throw exception
        assertThatThrownBy(() -> JobStatus.valueOf(null))
            .isInstanceOf(NullPointerException.class);
    }
}
