package com.company.cicd.jobexecutor.config;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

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

            // Use Jackson to parse the JSON message
            ObjectMapper mapper = new ObjectMapper();
            @SuppressWarnings("unchecked")
            Map<String, Object> messageMap = mapper.readValue(messageBody, Map.class);

            // Extract job information from the parsed JSON
            // Support both flat format and nested "job" object format
            String jobId = (String) messageMap.get("jobId");
            String executionId = (String) messageMap.get("executionId");
            String pipelineName = (String) messageMap.get("pipelineName");
            String stage = (String) messageMap.get("stage");
            String branch = (String) messageMap.get("branch");
            String commit = (String) messageMap.get("commit");
            
            // Check if message uses nested "job" object format
            @SuppressWarnings("unchecked")
            Map<String, Object> jobObj = (Map<String, Object>) messageMap.get("job");
            
            String jobName;
            String image;
            List<String> script;
            List<String> needs;
            
            if (jobObj != null) {
                // Nested format: extract from "job" object
                jobName = (String) jobObj.get("name");
                image = (String) jobObj.get("image");
                
                // Parse script from nested job object
                script = new java.util.ArrayList<>();
                Object scriptObj = jobObj.get("script");
                if (scriptObj instanceof String) {
                    script.add((String) scriptObj);
                } else if (scriptObj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> scriptList = (List<String>) scriptObj;
                    script.addAll(scriptList);
                }
                
                // Parse needs from nested job object
                @SuppressWarnings("unchecked")
                List<String> needsList = (List<String>) jobObj.get("needs");
                if (needsList != null) {
                    needs = needsList;
                } else {
                    needs = new java.util.ArrayList<>();
                }
            } else {
                // Flat format: extract from top level
                jobName = (String) messageMap.get("jobName");
                image = (String) messageMap.get("image");
                
                // Parse script array - handle both string and array formats
                script = new java.util.ArrayList<>();
                Object scriptObj = messageMap.get("script");
                if (scriptObj instanceof String) {
                    script.add((String) scriptObj);
                } else if (scriptObj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> scriptList = (List<String>) scriptObj;
                    script.addAll(scriptList);
                }
                
                // Parse needs array (dependencies)
                @SuppressWarnings("unchecked")
                List<String> needsList = (List<String>) messageMap.get("needs");
                if (needsList != null) {
                    needs = needsList;
                } else {
                    needs = new java.util.ArrayList<>();
                }
            }
            
            // Parse volumeMounts map
            @SuppressWarnings("unchecked")
            Map<String, String> volumeMounts = (Map<String, String>) messageMap.get("volumeMounts");
            if (volumeMounts == null) {
                volumeMounts = new java.util.HashMap<>();
            }
            
            // Parse artifacts array
            @SuppressWarnings("unchecked")
            List<String> artifacts = (List<String>) messageMap.get("artifacts");
            
            // Create JobExecutionRequest
            JobExecutionRequest jobRequest = new JobExecutionRequest();
            jobRequest.setJobId(jobId);
            jobRequest.setJobName(jobName);
            jobRequest.setStage(stage);
            jobRequest.setPipelineName(pipelineName);
            jobRequest.setImage(image);
            jobRequest.setScript(script);
            jobRequest.setNeeds(needs);
            // Set working directory to container path, not host path
            jobRequest.setWorkingDirectory("/workspace");
            jobRequest.setVolumeMounts(volumeMounts);
            jobRequest.setArtifacts(artifacts);
            
            // Set additional fields that might be needed
            if (executionId != null) {
                // Store executionId in environment variables for reference
                java.util.Map<String, String> environment = new java.util.HashMap<>();
                environment.put("EXECUTION_ID", executionId);
                if (branch != null) {
                    environment.put("GIT_BRANCH", branch);
                }
                if (commit != null) {
                    environment.put("GIT_COMMIT", commit);
                }
                jobRequest.setEnvironment(environment);
            }

            logger.info("Successfully converted message to JobExecutionRequest: jobId={}, jobName={}, stage={}, script={}", 
                       jobId, jobName, stage, script);

            return jobRequest;

        } catch (RuntimeException e) {
            // Re-throw runtime exceptions as they indicate programming errors
            throw e;
        } catch (Exception e) {
            logger.error("Failed to convert message to JobExecutionRequest: {}", e.getMessage(), e);
            throw new MessageConversionException("Failed to convert message to JobExecutionRequest", e);
        }
    }

}
