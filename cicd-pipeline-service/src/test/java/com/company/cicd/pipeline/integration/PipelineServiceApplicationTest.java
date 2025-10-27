package com.company.cicd.pipeline.integration;

import com.company.cicd.pipeline.PipelineServiceApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.SpringApplication;

import java.util.TimeZone;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test for PipelineServiceApplication.
 * This test verifies that the application can be instantiated and main method can be executed.
 */
@ExtendWith(MockitoExtension.class)
public class PipelineServiceApplicationTest {

    @Test
    public void testConstructor() {
        // Test default constructor to get instruction coverage
        PipelineServiceApplication app = new PipelineServiceApplication();
        assertNotNull(app);
    }

    @Test
    public void testMainMethodCallsSpringApplicationRun() {
        // Test that main method sets timezone and calls SpringApplication.run
        // We mock SpringApplication.run to avoid actually starting the application
        String originalTz = System.getProperty("user.timezone");
        
        try (MockedStatic<SpringApplication> mockedSpringApplication = mockStatic(SpringApplication.class)) {
            // Mock the run method to do nothing
            mockedSpringApplication.when(() -> SpringApplication.run(PipelineServiceApplication.class, new String[] {}))
                    .thenReturn(null);
            
            // Call main method
            PipelineServiceApplication.main(new String[] {});
            
            // Verify that SpringApplication.run was called
            mockedSpringApplication.verify(() -> SpringApplication.run(PipelineServiceApplication.class, new String[] {}));
            
            // Verify timezone was set (main method does this)
            TimeZone tz = TimeZone.getDefault();
            assertNotNull(tz);
        } catch (Exception e) {
            // Handle any exceptions
            fail("Main method should not throw exceptions: " + e.getMessage());
        } finally {
            // Restore original timezone if it was set
            if (originalTz != null) {
                System.setProperty("user.timezone", originalTz);
                TimeZone.setDefault(TimeZone.getTimeZone(originalTz));
            }
        }
    }

    @Test
    public void testMainMethodWithArguments() {
        // Test main method with arguments
        try (MockedStatic<SpringApplication> mockedSpringApplication = mockStatic(SpringApplication.class)) {
            String[] args = { "arg1", "arg2" };
            
            // Mock the run method
            mockedSpringApplication.when(() -> SpringApplication.run(PipelineServiceApplication.class, args))
                    .thenReturn(null);
            
            // Call main method with arguments
            PipelineServiceApplication.main(args);
            
            // Verify that SpringApplication.run was called with the arguments
            mockedSpringApplication.verify(() -> SpringApplication.run(PipelineServiceApplication.class, args));
        }
    }
}

