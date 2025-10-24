package com.company.cicd.pipeline;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main Spring Boot application for the CI/CD Pipeline Service.
 * This service provides HTTP API endpoints for pipeline execution
 * orchestration.
 */
@SpringBootApplication
@EnableConfigurationProperties
@EnableScheduling
@ComponentScan(basePackages = { "com.company.cicd.pipeline", "com.company.cicd.database" })
public class PipelineServiceApplication {

    public static void main(String[] args) {
        // Set default timezone to UTC for consistent timestamp handling
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(PipelineServiceApplication.class, args);
    }
}
