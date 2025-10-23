package com.company.cicd.cli.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceSimpleTest {

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService();
    }

    @Test
    void testDefaultConstructor() {
        ReportService defaultService = new ReportService();
        assertNotNull(defaultService);
    }

    @Test
    void testConstructorWithDependencyInjection() {
        ObjectMapper customMapper = new ObjectMapper();
        String customUrl = "http://custom:9090/api";

        ReportService customService = new ReportService(customMapper, customUrl);
        assertNotNull(customService);
    }

    @Test
    void testGetPipelineReportWithNullName() {
        assertThrows(Exception.class, () -> {
            reportService.getPipelineReport(null);
        });
    }

    @Test
    void testGetPipelineReportWithEmptyName() {
        assertThrows(Exception.class, () -> {
            reportService.getPipelineReport("");
        });
    }

    @Test
    void testGetRunReportWithNullPipelineName() {
        assertThrows(Exception.class, () -> {
            reportService.getRunReport(null, 1);
        });
    }

    @Test
    void testGetRunReportWithNullRunNo() {
        assertThrows(Exception.class, () -> {
            reportService.getRunReport("test-pipeline", null);
        });
    }

    @Test
    void testGetStageReportWithNullPipelineName() {
        assertThrows(Exception.class, () -> {
            reportService.getStageReport(null, 1, "build");
        });
    }

    @Test
    void testGetStageReportWithNullRunNo() {
        assertThrows(Exception.class, () -> {
            reportService.getStageReport("test-pipeline", null, "build");
        });
    }

    @Test
    void testGetStageReportWithNullStageName() {
        assertThrows(Exception.class, () -> {
            reportService.getStageReport("test-pipeline", 1, null);
        });
    }

    @Test
    void testGetJobReportWithNullPipelineName() {
        assertThrows(Exception.class, () -> {
            reportService.getJobReport(null, 1, "build", "compile");
        });
    }

    @Test
    void testGetJobReportWithNullRunNo() {
        assertThrows(Exception.class, () -> {
            reportService.getJobReport("test-pipeline", null, "build", "compile");
        });
    }

    @Test
    void testGetJobReportWithNullStageName() {
        assertThrows(Exception.class, () -> {
            reportService.getJobReport("test-pipeline", 1, null, "compile");
        });
    }

    @Test
    void testGetJobReportWithNullJobName() {
        assertThrows(Exception.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "build", null);
        });
    }

    @Test
    void testGetPipelineReportWithUnreachableService() {
        // Test with a service URL that's not reachable
        ReportService unreachableService = new ReportService(new ObjectMapper(), "http://localhost:9999/api/pipelines");
        assertThrows(Exception.class, () -> {
            unreachableService.getPipelineReport("test-pipeline");
        });
    }

    @Test
    void testGetRunReportWithUnreachableService() {
        // Test with a service URL that's not reachable
        ReportService unreachableService = new ReportService(new ObjectMapper(), "http://localhost:9999/api/pipelines");
        assertThrows(Exception.class, () -> {
            unreachableService.getRunReport("test-pipeline", 1);
        });
    }

    @Test
    void testGetStageReportWithUnreachableService() {
        // Test with a service URL that's not reachable
        ReportService unreachableService = new ReportService(new ObjectMapper(), "http://localhost:9999/api/pipelines");
        assertThrows(Exception.class, () -> {
            unreachableService.getStageReport("test-pipeline", 1, "build");
        });
    }

    @Test
    void testGetJobReportWithUnreachableService() {
        // Test with a service URL that's not reachable
        ReportService unreachableService = new ReportService(new ObjectMapper(), "http://localhost:9999/api/pipelines");
        assertThrows(Exception.class, () -> {
            unreachableService.getJobReport("test-pipeline", 1, "build", "compile");
        });
    }
}
