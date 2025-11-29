package com.company.cicd.jobexecutor.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI configuration for API documentation.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("CI/CD Job Executor Service API")
                        .version("1.0.0")
                        .description("Spring Boot service for executing individual jobs using Docker containers. " +
                                "This service provides REST APIs for job execution, status tracking, and health monitoring.")
                        .contact(new Contact()
                                .name("CI/CD Team")
                                .email("support@company.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0.html")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8082/job-executor")
                                .description("Local development server"),
                        new Server()
                                .url("https://api.company.com/job-executor")
                                .description("Production server")));
    }
}

