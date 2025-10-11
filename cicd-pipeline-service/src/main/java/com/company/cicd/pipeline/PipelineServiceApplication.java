package com.company.cicd.pipeline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Main Spring Boot application for the CI/CD Pipeline Service.
 * This service provides HTTP API endpoints for pipeline execution orchestration.
 */
@SpringBootApplication
@EnableConfigurationProperties
public class PipelineServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PipelineServiceApplication.class, args);
    }
}
