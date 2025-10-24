package com.company.cicd.database.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;

/**
 * Test configuration class for the database module.
 * This provides a Spring Boot application context for testing.
 */
@SpringBootApplication(exclude = {
    FlywayAutoConfiguration.class,
    LiquibaseAutoConfiguration.class,
    RabbitAutoConfiguration.class
})
@Import(DatabaseConfig.class)
@ComponentScan(basePackages = "com.company.cicd.database")
public class TestConfig {
    
    public static void main(String[] args) {
        SpringApplication.run(TestConfig.class, args);
    }
}
