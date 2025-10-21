package com.company.cicd.jobexecutor.config;

import com.company.cicd.common.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * RabbitMQ configuration for Job Executor Service.
 * Imports the common RabbitMQ configuration and adds service-specific configurations.
 */
@Configuration
@Import(RabbitMQConfig.class)
public class JobExecutorRabbitMQConfig {

    // Constants for magic numbers
    private static final int MAX_CONCURRENT_CONSUMERS = 10;

    @Autowired
    private JobMessageConverter jobMessageConverter;

    /**
     * Custom Rabbit listener container factory with JobMessageConverter.
     * This overrides the common configuration to use the custom message converter.
     *
     * @param connectionFactory the connection factory
     * @return the container factory
     */
    @Bean
    public SimpleRabbitListenerContainerFactory jobExecutorRabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jobMessageConverter);
        factory.setConcurrentConsumers(1);
        factory.setMaxConcurrentConsumers(MAX_CONCURRENT_CONSUMERS);
        factory.setPrefetchCount(1);
        return factory;
    }
}
