
package com.fitness.activityservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.boot.ApplicationRunner;
@Configuration
public class RabbitMqConfig {

    @Value("${rabbitmq.exchange.name}")
    private String exchange;

    @Value("${rabbitmq.queue.name}")
    private String queue;

    @Value("${rabbitmq.routing.key}")
    private String routingKey;

    @Value("${rabbitmq.dead-letter.exchange}")
    private String deadLetterExchangeName;

    @Value("${rabbitmq.dead-letter.queue}")
    private String deadLetterQueueName;

    @Value("${rabbitmq.dead-letter.routing-key}")
    private String deadLetterRoutingKey;

    // Existing main queue
    @Bean
    public Queue activityQueue() {
        return new Queue(queue, true);
    }

    // Existing main exchange
    @Bean
    public DirectExchange activityExchange() {
        return new DirectExchange(exchange, true, false);
    }

    // Existing main binding
    @Bean
    public Binding activityBinding(
            @Qualifier("activityQueue") Queue activityQueue,
            @Qualifier("activityExchange") DirectExchange activityExchange) {

        return BindingBuilder
                .bind(activityQueue)
                .to(activityExchange)
                .with(routingKey);
    }

    // Dead Letter Exchange
    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(
                deadLetterExchangeName, true, false);
    }

    // Dead Letter Queue
    @Bean
    public Queue activityDlq() {
        return new Queue(deadLetterQueueName, true);
    }

    // Bind Dead Letter Queue to Dead Letter Exchange
    @Bean
    public Binding deadLetterBinding(
            @Qualifier("activityDlq") Queue activityDlq,
            @Qualifier("deadLetterExchange")
            DirectExchange deadLetterExchange) {

        return BindingBuilder
                .bind(activityDlq)
                .to(deadLetterExchange)
                .with(deadLetterRoutingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
    @Bean
    public ApplicationRunner initializeRabbitMQ(AmqpAdmin amqpAdmin) {
        return args -> {
            System.out.println("Initializing RabbitMQ topology...");

            amqpAdmin.initialize();

            System.out.println("RabbitMQ topology initialization completed!");
        };
    }
}
