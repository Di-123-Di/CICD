package com.company.cicd.pipeline.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ configuration for Pipeline Service.
 * Defines queues, exchanges, and bindings for job execution.
 */
@Configuration
public class PipelineRabbitMQConfig {

    // Queue names
    public static final String JOB_QUEUE_NAME = "cicd.job.queue";
    public static final String JOB_DLQ_NAME = "cicd.job.dlq";
    public static final String JOB_STATUS_QUEUE_NAME = "cicd.job.status.queue";

    // Exchange names
    public static final String JOB_EXCHANGE_NAME = "cicd.job.exchange";
    public static final String JOB_STATUS_EXCHANGE_NAME = "cicd.job.status.exchange";

    // Routing keys
    public static final String JOB_ROUTING_KEY = "job.execute";
    public static final String JOB_STATUS_ROUTING_KEY = "job.status";
    
    // Constants for magic numbers
    private static final int JOB_QUEUE_TTL = 300000; // 5 minutes in milliseconds

    /**
     * Creates the main job execution queue.
     */
    @Bean
    public Queue jobQueue() {
        return QueueBuilder.durable(JOB_QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", JOB_EXCHANGE_NAME)
                .withArgument("x-dead-letter-routing-key", JOB_ROUTING_KEY + ".dlq")
                .withArgument("x-message-ttl", JOB_QUEUE_TTL) // 5 minutes TTL
                .build();
    }

    /**
     * Creates the dead letter queue for failed jobs.
     */
    @Bean
    public Queue jobDlq() {
        return QueueBuilder.durable(JOB_DLQ_NAME).build();
    }

    /**
     * Creates the job status queue.
     */
    @Bean
    public Queue jobStatusQueue() {
        return QueueBuilder.durable(JOB_STATUS_QUEUE_NAME).build();
    }

    /**
     * Creates the job execution exchange.
     */
    @Bean
    public DirectExchange jobExchange() {
        return new DirectExchange(JOB_EXCHANGE_NAME);
    }

    /**
     * Creates the job status exchange.
     */
    @Bean
    public DirectExchange jobStatusExchange() {
        return new DirectExchange(JOB_STATUS_EXCHANGE_NAME);
    }

    /**
     * Binds the job queue to the job exchange.
     */
    @Bean
    public Binding jobBinding() {
        return BindingBuilder
                .bind(jobQueue())
                .to(jobExchange())
                .with(JOB_ROUTING_KEY);
    }

    /**
     * Binds the job status queue to the job status exchange.
     */
    @Bean
    public Binding jobStatusBinding() {
        return BindingBuilder
                .bind(jobStatusQueue())
                .to(jobStatusExchange())
                .with(JOB_STATUS_ROUTING_KEY);
    }

    /**
     * Configures RabbitTemplate with JSON message converter.
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(new Jackson2JsonMessageConverter());
        return template;
    }
}
