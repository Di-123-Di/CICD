package com.company.cicd.database.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Configuration class for the database module.
 * Enables JPA repositories and entity scanning.
 */
@Configuration
@EnableJpaRepositories(basePackages = "com.company.cicd.database.repository")
@EntityScan(basePackages = "com.company.cicd.database.entity")
@EnableTransactionManagement
public class DatabaseConfig {
    // Configuration is handled by annotations
}
