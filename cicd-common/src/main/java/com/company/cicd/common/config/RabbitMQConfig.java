package com.company.cicd.common.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * RabbitMQ configuration for job execution messaging.
 * Defines queues, exchanges, and message routing for the CI/CD pipeline system.
 */
@Configuration
public class RabbitMQConfig {

    // Constants for magic numbers
    private static final int MAX_CONCURRENT_CONSUMERS = 10;
    private static final int MESSAGE_TTL = 300000; // 5 minutes in milliseconds

    // Queue names
    public static final String JOB_QUEUE_NAME = "cicd.job.queue";

    // Exchange names
    public static final String JOB_EXCHANGE_NAME = "cicd.job.exchange";

    // Routing keys
    public static final String JOB_ROUTING_KEY = "job.execute";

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
     * JSON message converter for serializing/deserializing messages.
     *
     * @return the message converter
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /**
     * RabbitTemplate with JSON message converter.
     *
     * @param connectionFactory the connection factory
     * @return the rabbit template
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }

    /**
     * Rabbit listener container factory with JSON message converter.
     *
     * @param connectionFactory the connection factory
     * @return the container factory
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        factory.setConcurrentConsumers(1);
        factory.setMaxConcurrentConsumers(MAX_CONCURRENT_CONSUMERS);
        factory.setPrefetchCount(1);
        return factory;
    }

    // Job execution queue configuration

    /**
     * Job execution exchange.
     *
     * @return the direct exchange
     */
    @Bean
    public DirectExchange jobExchange() {
        return new DirectExchange(JOB_EXCHANGE_NAME, true, false);
    }

    /**
     * Job execution queue.
     *
     * @return the queue
     */
    @Bean
    @Primary
    public Queue jobQueue() {
        return QueueBuilder.durable(JOB_QUEUE_NAME)
                .withArgument("x-message-ttl", MESSAGE_TTL) // 5 minutes TTL
                .build();
    }

    /**
     * Binding for job queue to job exchange.
     *
     * @param jobQueue the job queue
     * @param jobExchange the job exchange
     * @return the binding
     */
    @Bean
    public Binding jobBinding(@Qualifier("jobQueue") Queue jobQueue, @Qualifier("jobExchange") DirectExchange jobExchange) {
        return BindingBuilder
                .bind(jobQueue)
                .to(jobExchange)
                .with(JOB_ROUTING_KEY);
    }
}
