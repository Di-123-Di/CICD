package com.company.cicd.jobexecutor.config;

// import com.company.cicd.common.config.RabbitMQConfig;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * RabbitMQ configuration for Job Executor Service.
 * Imports the common RabbitMQ configuration and adds any service-specific configurations.
 */
@Configuration
// @Import(RabbitMQConfig.class)
public class JobExecutorRabbitMQConfig {
    // Service-specific RabbitMQ configurations can be added here if needed
}
