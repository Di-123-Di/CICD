package com.company.cicd.jobexecutor.config;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Custom message converter to convert RabbitMQ JobMessage to JobExecutionRequest.
 * This handles the message format mismatch between Pipeline Service and Job Executor Service.
 */
@Component
public class JobMessageConverter implements MessageConverter {

    private static final Logger logger = LoggerFactory.getLogger(JobMessageConverter.class);

    @Override
    public Message toMessage(Object object, org.springframework.amqp.core.MessageProperties messageProperties) throws MessageConversionException {
        // This converter is only used for receiving messages, not sending
        throw new UnsupportedOperationException("JobMessageConverter only supports message conversion from RabbitMQ");
    }

    @Override
    public Object fromMessage(Message message) throws MessageConversionException {
        try {
            logger.debug("Converting RabbitMQ message to JobExecutionRequest");
            
            // Get the message body as bytes
            byte[] body = message.getBody();
            if (body == null || body.length == 0) {
                throw new MessageConversionException("Message body is empty");
            }

            // Convert bytes to string
            String messageBody = new String(body, "UTF-8");
            logger.debug("Message body: {}", messageBody);

            // Parse the JSON message to extract JobMessage fields
            // For now, we'll create a simple parser that extracts the job information
            // In a real implementation, you would use a proper JSON parser like Jackson
            
            // Extract job information from the message
            // This is a simplified approach - in production, use proper JSON parsing
            String jobId = extractField(messageBody, "jobId");
            String jobName = extractField(messageBody, "jobName");
            String stage = extractField(messageBody, "stage");
            String pipelineName = extractField(messageBody, "pipelineName");
            String image = extractField(messageBody, "image");
            String workingDirectory = extractField(messageBody, "workingDirectory");
            String executionId = extractField(messageBody, "executionId");
            String runNumberStr = extractField(messageBody, "runNumber");
            String branch = extractField(messageBody, "branch");
            String commit = extractField(messageBody, "commit");

            // Parse script array (simplified - in production, use proper JSON array parsing)
            List<String> script = parseScriptArray(messageBody);
            
            // Parse needs array (simplified - in production, use proper JSON array parsing)
            List<String> needs = parseNeedsArray(messageBody);

            // Create JobExecutionRequest
            JobExecutionRequest jobRequest = new JobExecutionRequest();
            jobRequest.setJobId(jobId);
            jobRequest.setJobName(jobName);
            jobRequest.setStage(stage);
            jobRequest.setPipelineName(pipelineName);
            jobRequest.setImage(image);
            jobRequest.setScript(script);
            jobRequest.setWorkingDirectory(workingDirectory);

            logger.info("Successfully converted message to JobExecutionRequest: jobId={}, jobName={}, stage={}", 
                       jobId, jobName, stage);

            return jobRequest;

        } catch (Exception e) {
            logger.error("Failed to convert message to JobExecutionRequest: {}", e.getMessage(), e);
            throw new MessageConversionException("Failed to convert message to JobExecutionRequest", e);
        }
    }

    /**
     * Extract a field value from JSON-like message body.
     * This is a simplified parser - in production, use proper JSON parsing.
     */
    private String extractField(String messageBody, String fieldName) {
        try {
            String pattern = "\"" + fieldName + "\"\\s*:\\s*\"([^\"]+)\"";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(messageBody);
            if (m.find()) {
                return m.group(1);
            }
            return null;
        } catch (Exception e) {
            logger.warn("Failed to extract field {}: {}", fieldName, e.getMessage());
            return null;
        }
    }

    /**
     * Parse script array from JSON-like message body.
     * This is a simplified parser - in production, use proper JSON array parsing.
     */
    private List<String> parseScriptArray(String messageBody) {
        List<String> script = new java.util.ArrayList<>();
        try {
            // Look for script array in the message
            String pattern = "\"script\"\\s*:\\s*\\[([^\\]]+)\\]";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(messageBody);
            if (m.find()) {
                String scriptContent = m.group(1);
                // Split by comma and clean up quotes
                String[] parts = scriptContent.split(",");
                for (String part : parts) {
                    String cleaned = part.trim().replaceAll("^\"|\"$", "");
                    if (!cleaned.isEmpty()) {
                        script.add(cleaned);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to parse script array: {}", e.getMessage());
        }
        return script;
    }

    /**
     * Parse needs array from JSON-like message body.
     * This is a simplified parser - in production, use proper JSON array parsing.
     */
    private List<String> parseNeedsArray(String messageBody) {
        List<String> needs = new java.util.ArrayList<>();
        try {
            // Look for needs array in the message
            String pattern = "\"needs\"\\s*:\\s*\\[([^\\]]+)\\]";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(messageBody);
            if (m.find()) {
                String needsContent = m.group(1);
                // Split by comma and clean up quotes
                String[] parts = needsContent.split(",");
                for (String part : parts) {
                    String cleaned = part.trim().replaceAll("^\"|\"$", "");
                    if (!cleaned.isEmpty()) {
                        needs.add(cleaned);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to parse needs array: {}", e.getMessage());
        }
        return needs;
    }
}
