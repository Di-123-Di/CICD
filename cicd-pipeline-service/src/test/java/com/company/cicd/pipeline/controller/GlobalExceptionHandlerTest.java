package com.company.cicd.pipeline.controller;

import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @InjectMocks
    private GlobalExceptionHandler globalExceptionHandler;

    private BindingResult bindingResult;
    private MethodArgumentNotValidException methodArgumentNotValidException;

    @BeforeEach
    void setUp() {
        bindingResult = mock(BindingResult.class);
        methodArgumentNotValidException = mock(MethodArgumentNotValidException.class);
    }

    @Test
    void handleValidationException_WithSingleFieldError_ShouldReturnBadRequest() {
        // Given
        FieldError fieldError = new FieldError("pipelineName", "pipelineName", "Pipeline name is required");
        when(bindingResult.getFieldErrors()).thenReturn(Arrays.asList(fieldError));
        when(methodArgumentNotValidException.getBindingResult()).thenReturn(bindingResult);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleValidationException(methodArgumentNotValidException);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).contains("Validation error");
        assertThat(response.getBody().getMessage()).contains("pipelineName: Pipeline name is required");
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleValidationException_WithMultipleFieldErrors_ShouldReturnBadRequest() {
        // Given
        FieldError fieldError1 = new FieldError("pipelineName", "pipelineName", "Pipeline name is required");
        FieldError fieldError2 = new FieldError("jobs", "jobs", "At least one job is required");
        List<FieldError> fieldErrors = Arrays.asList(fieldError1, fieldError2);
        when(bindingResult.getFieldErrors()).thenReturn(fieldErrors);
        when(methodArgumentNotValidException.getBindingResult()).thenReturn(bindingResult);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleValidationException(methodArgumentNotValidException);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).contains("Validation error");
        assertThat(response.getBody().getMessage()).contains("pipelineName: Pipeline name is required");
        assertThat(response.getBody().getMessage()).contains("jobs: At least one job is required");
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleValidationException_WithEmptyFieldErrors_ShouldReturnBadRequest() {
        // Given
        when(bindingResult.getFieldErrors()).thenReturn(Arrays.asList());
        when(methodArgumentNotValidException.getBindingResult()).thenReturn(bindingResult);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleValidationException(methodArgumentNotValidException);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Validation error: ");
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleIllegalArgumentException_ShouldReturnBadRequest() {
        // Given
        String errorMessage = "Invalid pipeline configuration";
        IllegalArgumentException exception = new IllegalArgumentException(errorMessage);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleIllegalArgumentException(exception);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Invalid argument: " + errorMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleIllegalArgumentException_WithNullMessage_ShouldReturnBadRequest() {
        // Given
        IllegalArgumentException exception = new IllegalArgumentException();

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleIllegalArgumentException(exception);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Invalid argument: null");
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleGenericException_ShouldReturnInternalServerError() {
        // Given
        String errorMessage = "Database connection failed";
        RuntimeException exception = new RuntimeException(errorMessage);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleGenericException(exception);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error: " + errorMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleGenericException_WithNullMessage_ShouldReturnInternalServerError() {
        // Given
        RuntimeException exception = new RuntimeException();

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleGenericException(exception);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error: null");
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleGenericException_WithCheckedException_ShouldReturnInternalServerError() {
        // Given
        String errorMessage = "File not found";
        Exception exception = new Exception(errorMessage);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleGenericException(exception);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error: " + errorMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void handleGenericException_WithNestedException_ShouldReturnInternalServerError() {
        // Given
        String rootCauseMessage = "Root cause error";
        RuntimeException rootCause = new RuntimeException(rootCauseMessage);
        String wrapperMessage = "Wrapper error";
        RuntimeException exception = new RuntimeException(wrapperMessage, rootCause);

        // When
        ResponseEntity<PipelineExecutionResponse> response = globalExceptionHandler.handleGenericException(exception);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error: " + wrapperMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }
}
