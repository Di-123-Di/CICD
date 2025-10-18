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
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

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
    void jobQueue_ShouldCreateDurableQueueWithDeadLetterConfiguration() {
        // When
        Queue queue = rabbitMQConfig.jobQueue();

        // Then
        assertThat(queue).isNotNull();
        assertThat(queue.getName()).isEqualTo(RabbitMQConfig.JOB_QUEUE_NAME);
        assertThat(queue.isDurable()).isTrue();
        assertThat(queue.getArguments()).containsEntry("x-dead-letter-exchange", RabbitMQConfig.JOB_EXCHANGE_NAME);
        assertThat(queue.getArguments()).containsEntry("x-dead-letter-routing-key", RabbitMQConfig.JOB_ROUTING_KEY + ".dlq");
        assertThat(queue.getArguments()).containsEntry("x-message-ttl", 300000);
    }

    @Test
    void jobDeadLetterQueue_ShouldCreateDurableQueue() {
        // When
        Queue queue = rabbitMQConfig.jobDeadLetterQueue();

        // Then
        assertThat(queue).isNotNull();
        assertThat(queue.getName()).isEqualTo(RabbitMQConfig.JOB_DLQ_NAME);
        assertThat(queue.isDurable()).isTrue();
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
    void jobDeadLetterBinding_ShouldBindDeadLetterQueueToJobExchange() {
        // Given
        Queue jobDeadLetterQueue = rabbitMQConfig.jobDeadLetterQueue();
        DirectExchange jobExchange = rabbitMQConfig.jobExchange();

        // When
        Binding binding = rabbitMQConfig.jobDeadLetterBinding(jobDeadLetterQueue, jobExchange);

        // Then
        assertThat(binding).isNotNull();
        assertThat(binding.getDestination()).isEqualTo(jobDeadLetterQueue.getName());
        assertThat(binding.getExchange()).isEqualTo(jobExchange.getName());
        assertThat(binding.getRoutingKey()).isEqualTo(RabbitMQConfig.JOB_ROUTING_KEY + ".dlq");
    }

    @Test
    void jobStatusExchange_ShouldCreateDirectExchange() {
        // When
        DirectExchange exchange = rabbitMQConfig.jobStatusExchange();

        // Then
        assertThat(exchange).isNotNull();
        assertThat(exchange.getName()).isEqualTo(RabbitMQConfig.JOB_STATUS_EXCHANGE_NAME);
        assertThat(exchange.isDurable()).isTrue();
        assertThat(exchange.isAutoDelete()).isFalse();
    }

    @Test
    void jobStatusQueue_ShouldCreateDurableQueue() {
        // When
        Queue queue = rabbitMQConfig.jobStatusQueue();

        // Then
        assertThat(queue).isNotNull();
        assertThat(queue.getName()).isEqualTo(RabbitMQConfig.JOB_STATUS_QUEUE_NAME);
        assertThat(queue.isDurable()).isTrue();
    }

    @Test
    void jobStatusBinding_ShouldBindJobStatusQueueToJobStatusExchange() {
        // Given
        Queue jobStatusQueue = rabbitMQConfig.jobStatusQueue();
        DirectExchange jobStatusExchange = rabbitMQConfig.jobStatusExchange();

        // When
        Binding binding = rabbitMQConfig.jobStatusBinding(jobStatusQueue, jobStatusExchange);

        // Then
        assertThat(binding).isNotNull();
        assertThat(binding.getDestination()).isEqualTo(jobStatusQueue.getName());
        assertThat(binding.getExchange()).isEqualTo(jobStatusExchange.getName());
        assertThat(binding.getRoutingKey()).isEqualTo(RabbitMQConfig.JOB_STATUS_ROUTING_KEY);
    }

    @Test
    void constants_ShouldHaveCorrectValues() {
        // Then
        assertThat(RabbitMQConfig.JOB_QUEUE_NAME).isEqualTo("cicd.job.queue");
        assertThat(RabbitMQConfig.JOB_DLQ_NAME).isEqualTo("cicd.job.dlq");
        assertThat(RabbitMQConfig.JOB_STATUS_QUEUE_NAME).isEqualTo("cicd.job.status.queue");
        assertThat(RabbitMQConfig.JOB_EXCHANGE_NAME).isEqualTo("cicd.job.exchange");
        assertThat(RabbitMQConfig.JOB_STATUS_EXCHANGE_NAME).isEqualTo("cicd.job.status.exchange");
        assertThat(RabbitMQConfig.JOB_ROUTING_KEY).isEqualTo("job.execute");
        assertThat(RabbitMQConfig.JOB_STATUS_ROUTING_KEY).isEqualTo("job.status");
    }
}
