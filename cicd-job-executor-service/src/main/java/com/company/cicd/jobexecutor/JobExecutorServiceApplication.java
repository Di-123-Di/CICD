package com.company.cicd.jobexecutor;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Main application class for the Job Executor Service.
 */
@SpringBootApplication(scanBasePackages = { "com.company.cicd.jobexecutor", "com.company.cicd.database" })
@EnableAsync
public class JobExecutorServiceApplication {

    public static void main(String[] args) {
        // Set default timezone to UTC for consistent timestamp handling
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(JobExecutorServiceApplication.class, args);
    }
}
