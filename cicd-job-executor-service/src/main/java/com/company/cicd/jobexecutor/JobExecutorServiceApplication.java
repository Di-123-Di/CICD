package com.company.cicd.jobexecutor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Main application class for the Job Executor Service.
 */
@SpringBootApplication
@EnableAsync
@ComponentScan(basePackages = { "com.company.cicd.jobexecutor", "com.company.cicd.database" })
public class JobExecutorServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(JobExecutorServiceApplication.class, args);
    }
}
