package com.company.cicd.pipeline.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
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

    // Exchange names
    public static final String JOB_EXCHANGE_NAME = "cicd.job.exchange";

    // Routing keys
    public static final String JOB_ROUTING_KEY = "job.execute";
    
    // Constants for magic numbers
    private static final int JOB_QUEUE_TTL = 300000; // 5 minutes in milliseconds

    /**
     * RabbitAdmin with ignoreDeclarationExceptions enabled.
     * This allows the application to start even if queues already exist with different arguments.
     *
     * @param connectionFactory the connection factory
     * @return the rabbit admin
     */
    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        admin.setIgnoreDeclarationExceptions(true);
        return admin;
    }

    /**
     * Creates the main job execution queue.
     */
    @Bean
    public Queue jobQueue() {
        return QueueBuilder.durable(JOB_QUEUE_NAME)
                .withArgument("x-message-ttl", JOB_QUEUE_TTL) // 5 minutes TTL
                .build();
    }

    /**
     * Creates the job execution exchange.
     */
    @Bean
    public DirectExchange jobExchange() {
        return new DirectExchange(JOB_EXCHANGE_NAME);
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
     * Configures RabbitTemplate with JSON message converter.
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(new Jackson2JsonMessageConverter());
        return template;
    }
}
