package com.company.cicd.database.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for DatabaseConfig class to increase code coverage.
 */
public class DatabaseConfigTest {

    @Test
    void testDatabaseConfigClass() {
        // Test that the DatabaseConfig class can be instantiated
        DatabaseConfig config = new DatabaseConfig();

        // Verify the class is not null
        assertThat(config).isNotNull();

        // Verify the class is properly annotated
        assertThat(DatabaseConfig.class.isAnnotationPresent(org.springframework.context.annotation.Configuration.class))
                .isTrue();
        assertThat(DatabaseConfig.class
                .isAnnotationPresent(org.springframework.data.jpa.repository.config.EnableJpaRepositories.class))
                .isTrue();
        assertThat(DatabaseConfig.class
                .isAnnotationPresent(org.springframework.boot.autoconfigure.domain.EntityScan.class)).isTrue();
        assertThat(DatabaseConfig.class
                .isAnnotationPresent(org.springframework.transaction.annotation.EnableTransactionManagement.class))
                .isTrue();
    }

    @Test
    void testDatabaseConfigAnnotations() {
        // Test EnableJpaRepositories annotation
        org.springframework.data.jpa.repository.config.EnableJpaRepositories jpaRepos = DatabaseConfig.class
                .getAnnotation(org.springframework.data.jpa.repository.config.EnableJpaRepositories.class);
        assertThat(jpaRepos).isNotNull();
        assertThat(jpaRepos.basePackages()).containsExactly("com.company.cicd.database.repository");

        // Test EntityScan annotation
        org.springframework.boot.autoconfigure.domain.EntityScan entityScan = DatabaseConfig.class
                .getAnnotation(org.springframework.boot.autoconfigure.domain.EntityScan.class);
        assertThat(entityScan).isNotNull();
        assertThat(entityScan.basePackages()).containsExactly("com.company.cicd.database.entity");
    }
}
