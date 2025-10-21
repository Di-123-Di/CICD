package com.company.cicd.common.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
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
    public static final String JOB_DLQ_NAME = "cicd.job.dlq";
    public static final String JOB_RETRY_EXHAUSTED_DLQ_NAME = "job.retry.exhausted.dlq";
    public static final String JOB_STATUS_QUEUE_NAME = "cicd.job.status.queue";

    // Exchange names
    public static final String JOB_EXCHANGE_NAME = "cicd.job.exchange";
    public static final String JOB_STATUS_EXCHANGE_NAME = "cicd.job.status.exchange";

    // Routing keys
    public static final String JOB_ROUTING_KEY = "job.execute";
    public static final String JOB_STATUS_ROUTING_KEY = "job.status";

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
     * Job execution queue with dead letter queue configuration.
     *
     * @return the queue
     */
    @Bean
    @Primary
    public Queue jobQueue() {
        return QueueBuilder.durable(JOB_QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", JOB_EXCHANGE_NAME)
                .withArgument("x-dead-letter-routing-key", JOB_ROUTING_KEY + ".dlq")
                .withArgument("x-message-ttl", MESSAGE_TTL) // 5 minutes TTL
                .build();
    }

    /**
     * Dead letter queue for failed job messages.
     *
     * @return the dead letter queue
     */
    @Bean
    public Queue jobDeadLetterQueue() {
        return QueueBuilder.durable(JOB_DLQ_NAME).build();
    }

    /**
     * Dead letter queue for jobs that have exhausted retry attempts.
     *
     * @return the retry exhausted dead letter queue
     */
    @Bean
    public Queue jobRetryExhaustedDeadLetterQueue() {
        return QueueBuilder.durable(JOB_RETRY_EXHAUSTED_DLQ_NAME).build();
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

    /**
     * Binding for dead letter queue.
     *
     * @param jobDeadLetterQueue the dead letter queue
     * @param jobExchange the job exchange
     * @return the binding
     */
    @Bean
    public Binding jobDeadLetterBinding(@Qualifier("jobDeadLetterQueue") Queue jobDeadLetterQueue, @Qualifier("jobExchange") DirectExchange jobExchange) {
        return BindingBuilder
                .bind(jobDeadLetterQueue)
                .to(jobExchange)
                .with(JOB_ROUTING_KEY + ".dlq");
    }

    /**
     * Binding for retry exhausted dead letter queue.
     *
     * @param jobRetryExhaustedDeadLetterQueue the retry exhausted dead letter queue
     * @param jobExchange the job exchange
     * @return the binding
     */
    @Bean
    public Binding jobRetryExhaustedDeadLetterBinding(@Qualifier("jobRetryExhaustedDeadLetterQueue") Queue jobRetryExhaustedDeadLetterQueue, @Qualifier("jobExchange") DirectExchange jobExchange) {
        return BindingBuilder
                .bind(jobRetryExhaustedDeadLetterQueue)
                .to(jobExchange)
                .with(JOB_ROUTING_KEY + ".retry.exhausted");
    }

    // Job status queue configuration

    /**
     * Job status exchange.
     *
     * @return the direct exchange
     */
    @Bean
    public DirectExchange jobStatusExchange() {
        return new DirectExchange(JOB_STATUS_EXCHANGE_NAME, true, false);
    }

    /**
     * Job status queue.
     *
     * @return the queue
     */
    @Bean
    public Queue jobStatusQueue() {
        return QueueBuilder.durable(JOB_STATUS_QUEUE_NAME).build();
    }

    /**
     * Binding for job status queue to job status exchange.
     *
     * @param jobStatusQueue the job status queue
     * @param jobStatusExchange the job status exchange
     * @return the binding
     */
    @Bean
    public Binding jobStatusBinding(@Qualifier("jobStatusQueue") Queue jobStatusQueue, @Qualifier("jobStatusExchange") DirectExchange jobStatusExchange) {
        return BindingBuilder
                .bind(jobStatusQueue)
                .to(jobStatusExchange)
                .with(JOB_STATUS_ROUTING_KEY);
    }
}
