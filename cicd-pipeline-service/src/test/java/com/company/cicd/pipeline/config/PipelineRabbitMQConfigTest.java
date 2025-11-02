package com.company.cicd.pipeline.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests for PipelineRabbitMQConfig.
 */
class PipelineRabbitMQConfigTest {

    private PipelineRabbitMQConfig config = new PipelineRabbitMQConfig();

    @Test
    void testConstants() {
        assertEquals("cicd.job.queue", PipelineRabbitMQConfig.JOB_QUEUE_NAME);
        assertEquals("cicd.job.exchange", PipelineRabbitMQConfig.JOB_EXCHANGE_NAME);
        assertEquals("job.execute", PipelineRabbitMQConfig.JOB_ROUTING_KEY);
    }

    @Test
    void testJobQueue() {
        Queue queue = config.jobQueue();
        assertNotNull(queue);
        assertEquals(PipelineRabbitMQConfig.JOB_QUEUE_NAME, queue.getName());
        assertTrue(queue.isDurable());
    }

    @Test
    void testJobExchange() {
        DirectExchange exchange = config.jobExchange();
        assertNotNull(exchange);
        assertEquals(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME, exchange.getName());
    }

    @Test
    void testJobBinding() {
        Binding binding = config.jobBinding();
        assertNotNull(binding);
        assertEquals(PipelineRabbitMQConfig.JOB_ROUTING_KEY, binding.getRoutingKey());
    }

    @Test
    void testRabbitTemplate() {
        ConnectionFactory connectionFactory = mock(ConnectionFactory.class);
        
        RabbitTemplate template = config.rabbitTemplate(connectionFactory);
        
        assertNotNull(template);
        assertNotNull(template.getMessageConverter());
    }
}
