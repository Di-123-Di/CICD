package com.company.cicd.common.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class RabbitMQConfigTest {

    @Mock
    private ConnectionFactory connectionFactory;

    private RabbitMQConfig rabbitMQConfig = new RabbitMQConfig();

    @Test
    void jsonMessageConverter_ShouldReturnJackson2JsonMessageConverter() {
        // When
        MessageConverter converter = rabbitMQConfig.jsonMessageConverter();

        // Then
        assertThat(converter).isNotNull();
        assertThat(converter).isInstanceOf(org.springframework.amqp.support.converter.Jackson2JsonMessageConverter.class);
    }

    @Test
    void rabbitTemplate_ShouldConfigureWithJsonConverter() {
        // When
        RabbitTemplate template = rabbitMQConfig.rabbitTemplate(connectionFactory);

        // Then
        assertThat(template).isNotNull();
        assertThat(template.getMessageConverter()).isNotNull();
        assertThat(template.getMessageConverter()).isInstanceOf(org.springframework.amqp.support.converter.Jackson2JsonMessageConverter.class);
    }

    @Test
    void rabbitListenerContainerFactory_ShouldConfigureCorrectly() {
        // When
        SimpleRabbitListenerContainerFactory factory = rabbitMQConfig.rabbitListenerContainerFactory(connectionFactory);

        // Then
        assertThat(factory).isNotNull();
        // Note: SimpleRabbitListenerContainerFactory doesn't expose getters for configuration
        // We can only verify that the factory was created successfully
    }

    @Test
    void jobExchange_ShouldCreateDirectExchange() {
        // When
        DirectExchange exchange = rabbitMQConfig.jobExchange();

        // Then
        assertThat(exchange).isNotNull();
        assertThat(exchange.getName()).isEqualTo(RabbitMQConfig.JOB_EXCHANGE_NAME);
        assertThat(exchange.isDurable()).isTrue();
        assertThat(exchange.isAutoDelete()).isFalse();
    }

    @Test
    void jobQueue_ShouldCreateDurableQueue() {
        // When
        Queue queue = rabbitMQConfig.jobQueue();

        // Then
        assertThat(queue).isNotNull();
        assertThat(queue.getName()).isEqualTo(RabbitMQConfig.JOB_QUEUE_NAME);
        assertThat(queue.isDurable()).isTrue();
        assertThat(queue.getArguments()).containsEntry("x-message-ttl", 300000);
        // Dead letter queue configuration removed - queue should not have DLQ arguments
        assertThat(queue.getArguments()).doesNotContainKey("x-dead-letter-exchange");
        assertThat(queue.getArguments()).doesNotContainKey("x-dead-letter-routing-key");
    }

    @Test
    void jobBinding_ShouldBindJobQueueToJobExchange() {
        // Given
        Queue jobQueue = rabbitMQConfig.jobQueue();
        DirectExchange jobExchange = rabbitMQConfig.jobExchange();

        // When
        Binding binding = rabbitMQConfig.jobBinding(jobQueue, jobExchange);

        // Then
        assertThat(binding).isNotNull();
        assertThat(binding.getDestination()).isEqualTo(jobQueue.getName());
        assertThat(binding.getExchange()).isEqualTo(jobExchange.getName());
        assertThat(binding.getRoutingKey()).isEqualTo(RabbitMQConfig.JOB_ROUTING_KEY);
    }

    @Test
    void constants_ShouldHaveCorrectValues() {
        // Then
        assertThat(RabbitMQConfig.JOB_QUEUE_NAME).isEqualTo("cicd.job.queue");
        assertThat(RabbitMQConfig.JOB_EXCHANGE_NAME).isEqualTo("cicd.job.exchange");
        assertThat(RabbitMQConfig.JOB_ROUTING_KEY).isEqualTo("job.execute");
    }
}
