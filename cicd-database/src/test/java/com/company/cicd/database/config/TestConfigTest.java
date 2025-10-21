package com.company.cicd.database.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for TestConfig class to increase code coverage.
 */
public class TestConfigTest {

    @Test
    void testTestConfigClass() {
        // Test that the TestConfig class can be instantiated
        TestConfig config = new TestConfig();

        // Verify the class is not null
        assertThat(config).isNotNull();

        // Verify the class is properly annotated
        assertThat(TestConfig.class
                .isAnnotationPresent(org.springframework.boot.autoconfigure.SpringBootApplication.class)).isTrue();
        assertThat(TestConfig.class.isAnnotationPresent(org.springframework.context.annotation.ComponentScan.class))
                .isTrue();
        assertThat(TestConfig.class.isAnnotationPresent(org.springframework.context.annotation.Import.class)).isTrue();
    }

    @Test
    void testTestConfigAnnotations() {
        // Test SpringBootApplication annotation
        org.springframework.boot.autoconfigure.SpringBootApplication springBootApp = TestConfig.class
                .getAnnotation(org.springframework.boot.autoconfigure.SpringBootApplication.class);
        assertThat(springBootApp).isNotNull();

        // Test ComponentScan annotation
        org.springframework.context.annotation.ComponentScan componentScan = TestConfig.class
                .getAnnotation(org.springframework.context.annotation.ComponentScan.class);
        assertThat(componentScan).isNotNull();
        assertThat(componentScan.basePackages()).containsExactly("com.company.cicd.database");

        // Test Import annotation
        org.springframework.context.annotation.Import importAnnotation = TestConfig.class
                .getAnnotation(org.springframework.context.annotation.Import.class);
        assertThat(importAnnotation).isNotNull();
        assertThat(importAnnotation.value()).containsExactly(DatabaseConfig.class);
    }

    @Test
    void testTestConfigMainMethod() {
        // Test that the main method exists and can be called
        // Note: We can't easily test the main method without starting Spring Boot,
        // but we can verify it exists and has the correct signature
        try {
            TestConfig.class.getMethod("main", String[].class);
        } catch (NoSuchMethodException e) {
            throw new AssertionError("main method not found", e);
        }
    }
}
