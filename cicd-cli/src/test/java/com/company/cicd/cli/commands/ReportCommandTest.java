package com.company.cicd.cli.commands;

import com.company.cicd.cli.service.ReportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fusesource.jansi.Ansi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ReportCommand.
 */
@ExtendWith(MockitoExtension.class)
class ReportCommandTest {

    private ReportCommand reportCommand;
    @Mock
    private ReportService mockReportService;

    @BeforeEach
    void setUp() {
        reportCommand = new ReportCommand(mockReportService);
    }

    @Test
    void testDefaultConstructor() {
        // Act
        ReportCommand command = new ReportCommand();

        // Assert
        assertNotNull(command);
    }

    @Test
    void testConstructorWithReportService() {
        // Act
        ReportCommand command = new ReportCommand(mockReportService);

        // Assert
        assertNotNull(command);
    }

    @Test
    void testExecute_PipelineReport() throws Exception {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = null;
        reportCommand.stageName = null;
        reportCommand.jobName = null;

        String expectedReport = "pipeline:\n  name: test-pipeline\n  runs: []";
        when(mockReportService.getPipelineReport("test-pipeline")).thenReturn(expectedReport);

        // Act
        String result = reportCommand.execute();

        // Assert
        assertEquals(expectedReport, result);
        verify(mockReportService).getPipelineReport("test-pipeline");
        verify(mockReportService, never()).getRunReport(any(), any());
        verify(mockReportService, never()).getStageReport(any(), any(), any());
        verify(mockReportService, never()).getJobReport(any(), any(), any(), any());
    }

    @Test
    void testExecute_RunReport() throws Exception {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = 1;
        reportCommand.stageName = null;
        reportCommand.jobName = null;

        String expectedReport = "pipeline:\n  name: test-pipeline\n  run-no: 1\n  status: success";
        when(mockReportService.getRunReport("test-pipeline", 1)).thenReturn(expectedReport);

        // Act
        String result = reportCommand.execute();

        // Assert
        assertEquals(expectedReport, result);
        verify(mockReportService).getRunReport("test-pipeline", 1);
        verify(mockReportService, never()).getPipelineReport(any());
        verify(mockReportService, never()).getStageReport(any(), any(), any());
        verify(mockReportService, never()).getJobReport(any(), any(), any(), any());
    }

    @Test
    void testExecute_StageReport() throws Exception {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = 1;
        reportCommand.stageName = "build";
        reportCommand.jobName = null;

        String expectedReport = "pipeline:\n  name: test-pipeline\n  run-no: 1\n  stage:\n    name: build";
        when(mockReportService.getStageReport("test-pipeline", 1, "build")).thenReturn(expectedReport);

        // Act
        String result = reportCommand.execute();

        // Assert
        assertEquals(expectedReport, result);
        verify(mockReportService).getStageReport("test-pipeline", 1, "build");
        verify(mockReportService, never()).getPipelineReport(any());
        verify(mockReportService, never()).getRunReport(any(), any());
        verify(mockReportService, never()).getJobReport(any(), any(), any(), any());
    }

    @Test
    void testExecute_JobReport() throws Exception {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = 1;
        reportCommand.stageName = "build";
        reportCommand.jobName = "compile";

        String expectedReport = "pipeline:\n  name: test-pipeline\n  run-no: 1\n  stage:\n    name: build\n    job:\n      name: compile";
        when(mockReportService.getJobReport("test-pipeline", 1, "build", "compile")).thenReturn(expectedReport);

        // Act
        String result = reportCommand.execute();

        // Assert
        assertEquals(expectedReport, result);
        verify(mockReportService).getJobReport("test-pipeline", 1, "build", "compile");
        verify(mockReportService, never()).getPipelineReport(any());
        verify(mockReportService, never()).getRunReport(any(), any());
        verify(mockReportService, never()).getStageReport(any(), any(), any());
    }

    @Test
    void testExecute_ThrowsException() throws Exception {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = null;
        reportCommand.stageName = null;
        reportCommand.jobName = null;

        when(mockReportService.getPipelineReport("test-pipeline"))
                .thenThrow(new IllegalArgumentException("Pipeline not found"));

        // Act & Assert
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.execute();
        });

        assertEquals("Pipeline not found", exception.getMessage());
        verify(mockReportService).getPipelineReport("test-pipeline");
    }

    @Test
    void testValidateArguments_MissingPipelineName() {
        // Arrange
        reportCommand.pipelineName = null;

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.validateArguments();
        });

        assertEquals("Pipeline name is required", exception.getMessage());
    }

    @Test
    void testValidateArguments_EmptyPipelineName() {
        // Arrange
        reportCommand.pipelineName = "";

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.validateArguments();
        });

        assertEquals("Pipeline name is required", exception.getMessage());
    }

    @Test
    void testValidateArguments_StageWithoutRun() {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = null;
        reportCommand.stageName = "build";

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.validateArguments();
        });

        assertEquals("Run number is required when stage name is specified", exception.getMessage());
    }

    @Test
    void testValidateArguments_JobWithoutStage() {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = 1;
        reportCommand.stageName = null;
        reportCommand.jobName = "compile";

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.validateArguments();
        });

        assertEquals("Stage name is required when job name is specified", exception.getMessage());
    }

    @Test
    void testValidateArguments_InvalidRunNumber() {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = 0;

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.validateArguments();
        });

        assertEquals("Run number must be positive", exception.getMessage());
    }

    @Test
    void testValidateArguments_NegativeRunNumber() {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = -1;

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportCommand.validateArguments();
        });

        assertEquals("Run number must be positive", exception.getMessage());
    }

    @Test
    void testValidateArguments_ValidArguments() {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = 1;
        reportCommand.stageName = "build";
        reportCommand.jobName = "compile";

        // Act & Assert - should not throw exception
        assertDoesNotThrow(() -> {
            reportCommand.validateArguments();
        });
    }

    @Test
    void testValidateArguments_ValidPipelineOnly() {
        // Arrange
        reportCommand.pipelineName = "test-pipeline";
        reportCommand.runNo = null;
        reportCommand.stageName = null;
        reportCommand.jobName = null;

        // Act & Assert - should not throw exception
        assertDoesNotThrow(() -> {
            reportCommand.validateArguments();
        });
    }

    @Test
    void testIsTestEnvironment() {
        // Act
        boolean result = reportCommand.isTestEnvironment();

        // Assert - should return true in test environment
        assertTrue(result);
    }

    @Test
    void testColorize_WithColors() {
        // Arrange
        reportCommand.noColor = false;
        String text = "test";
        Ansi.Color color = Ansi.Color.RED;

        // Act
        String result = reportCommand.colorize(text, color);

        // Assert
        assertNotNull(result);
        assertTrue(result.contains(text));
    }

    @Test
    void testColorize_NoColor() {
        // Arrange
        reportCommand.noColor = true;
        String text = "test";
        Ansi.Color color = Ansi.Color.RED;

        // Act
        String result = reportCommand.colorize(text, color);

        // Assert
        assertEquals(text, result);
    }

    @Test
    void testGetStatusColor_Success() {
        // Act
        Ansi.Color result = reportCommand.getStatusColor("success");

        // Assert
        assertEquals(Ansi.Color.GREEN, result);
    }

    @Test
    void testGetStatusColor_Failed() {
        // Act
        Ansi.Color result = reportCommand.getStatusColor("failed");

        // Assert
        assertEquals(Ansi.Color.RED, result);
    }

    @Test
    void testGetStatusColor_Running() {
        // Act
        Ansi.Color result = reportCommand.getStatusColor("running");

        // Assert
        assertEquals(Ansi.Color.YELLOW, result);
    }

    @Test
    void testGetStatusColor_Pending() {
        // Act
        Ansi.Color result = reportCommand.getStatusColor("pending");

        // Assert
        assertEquals(Ansi.Color.BLUE, result);
    }

    @Test
    void testGetStatusColor_Unknown() {
        // Act
        Ansi.Color result = reportCommand.getStatusColor("unknown");

        // Assert
        assertEquals(Ansi.Color.WHITE, result);
    }

    @Test
    void testGetStatusColor_CaseInsensitive() {
        // Act
        Ansi.Color result = reportCommand.getStatusColor("SUCCESS");

        // Assert
        assertEquals(Ansi.Color.GREEN, result);
    }

    @Test
    void testColorizeKeyValue() {
        // Arrange
        reportCommand.noColor = false;
        String line = "name: test-value";
        Ansi.Color keyColor = Ansi.Color.YELLOW;
        Ansi.Color valueColor = Ansi.Color.WHITE;

        // Act
        String result = reportCommand.colorizeKeyValue(line, keyColor, valueColor);

        // Assert
        assertNotNull(result);
        assertTrue(result.contains("name:"));
        assertTrue(result.contains("test-value"));
    }

    @Test
    void testColorizeKeyValue_NoColon() {
        // Arrange
        reportCommand.noColor = false;
        String line = "no-colon-here";
        Ansi.Color keyColor = Ansi.Color.YELLOW;
        Ansi.Color valueColor = Ansi.Color.WHITE;

        // Act
        String result = reportCommand.colorizeKeyValue(line, keyColor, valueColor);

        // Assert
        assertEquals(line, result);
    }
}
