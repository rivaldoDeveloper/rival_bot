package com.rival.user_service_api.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Mesma fila que o email-service declara (rivalbot-configs/email-service.yml). Declarada também aqui
 * para que nenhum pedido se perca se este serviço subir primeiro.
 */
@Configuration
@ConditionalOnProperty(name = "rival.rabbitmq.enabled", havingValue = "true")
public class EmailQueueConfig {

    public static final String EXCHANGE = "rival.notification.exchange";
    public static final String QUEUE = "rival.email.queue";
    public static final String ROUTING_KEY = "rival.email.routing-key";

    @Bean
    public DirectExchange notificationExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    public Queue emailQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding emailBinding(Queue emailQueue, DirectExchange notificationExchange) {
        return BindingBuilder.bind(emailQueue).to(notificationExchange).with(ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
