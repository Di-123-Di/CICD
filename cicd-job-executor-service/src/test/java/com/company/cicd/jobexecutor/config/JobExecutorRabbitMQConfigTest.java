package com.company.cicd.jobexecutor.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for JobExecutorRabbitMQConfig.
 */
@ExtendWith(MockitoExtension.class)
class JobExecutorRabbitMQConfigTest {

    @Mock
    private ConnectionFactory connectionFactory;

    @Mock
    private JobMessageConverter jobMessageConverter;

    private JobExecutorRabbitMQConfig jobExecutorRabbitMQConfig;

    @BeforeEach
    void setUp() {
        jobExecutorRabbitMQConfig = new JobExecutorRabbitMQConfig();
        // Use reflection to set the private field for testing
        try {
            java.lang.reflect.Field field = JobExecutorRabbitMQConfig.class.getDeclaredField("jobMessageConverter");
            field.setAccessible(true);
            field.set(jobExecutorRabbitMQConfig, jobMessageConverter);
        } catch (Exception e) {
            throw new RuntimeException("Failed to set jobMessageConverter field", e);
        }
    }

    @Test
    void testJobExecutorRabbitListenerContainerFactory_ShouldCreateFactory() {
        // When
        SimpleRabbitListenerContainerFactory factory = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(connectionFactory);

        // Then
        assertNotNull(factory);
    }

    @Test
    void testJobExecutorRabbitListenerContainerFactory_WithNullConnectionFactory_ShouldCreateFactory() {
        // When
        SimpleRabbitListenerContainerFactory factory = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(null);

        // Then
        assertNotNull(factory);
    }

    @Test
    void testJobExecutorRabbitListenerContainerFactory_WithNullMessageConverter_ShouldCreateFactory() {
        // Given
        JobExecutorRabbitMQConfig configWithNullConverter = new JobExecutorRabbitMQConfig();
        try {
            java.lang.reflect.Field field = JobExecutorRabbitMQConfig.class.getDeclaredField("jobMessageConverter");
            field.setAccessible(true);
            field.set(configWithNullConverter, null);
        } catch (Exception e) {
            throw new RuntimeException("Failed to set jobMessageConverter field to null", e);
        }

        // When
        SimpleRabbitListenerContainerFactory factory = configWithNullConverter
                .jobExecutorRabbitListenerContainerFactory(connectionFactory);

        // Then
        assertNotNull(factory);
    }

    @Test
    void testJobExecutorRabbitListenerContainerFactory_ShouldReturnNewInstanceEachTime() {
        // When
        SimpleRabbitListenerContainerFactory factory1 = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(connectionFactory);
        SimpleRabbitListenerContainerFactory factory2 = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(connectionFactory);

        // Then
        assertNotNull(factory1);
        assertNotNull(factory2);
        assertNotSame(factory1, factory2);
    }

    @Test
    void testJobExecutorRabbitListenerContainerFactory_WithDifferentConnectionFactories_ShouldCreateDifferentFactories() {
        // Given
        ConnectionFactory connectionFactory1 = mock(ConnectionFactory.class);
        ConnectionFactory connectionFactory2 = mock(ConnectionFactory.class);

        // When
        SimpleRabbitListenerContainerFactory factory1 = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(connectionFactory1);
        SimpleRabbitListenerContainerFactory factory2 = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(connectionFactory2);

        // Then
        assertNotNull(factory1);
        assertNotNull(factory2);
        assertNotSame(factory1, factory2);
    }

    @Test
    void testJobExecutorRabbitListenerContainerFactory_ShouldHaveCorrectConfiguration() {
        // When
        SimpleRabbitListenerContainerFactory factory = jobExecutorRabbitMQConfig
                .jobExecutorRabbitListenerContainerFactory(connectionFactory);

        // Then
        assertNotNull(factory);
        // Note: SimpleRabbitListenerContainerFactory doesn't expose getters for configuration
        // We can only verify that the factory was created successfully
    }
}