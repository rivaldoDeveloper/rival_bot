package com.rival.user_service_api.service;

import com.rival.user_service_api.entity.PasswordResetEntity;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import static com.rival.user_service_api.config.EmailQueueConfig.EXCHANGE;
import static com.rival.user_service_api.config.EmailQueueConfig.ROUTING_KEY;

/** Publica na fila: se o email-service estiver parado, o pedido espera por ele. */
@Component
@ConditionalOnProperty(name = "rival.rabbitmq.enabled", havingValue = "true")
public class QueueEmailGateway implements EmailGateway {

    // Não adianta entregar um código que já venceu
    private static final String EXPIRATION_MS = String.valueOf(PasswordResetEntity.CODE_VALIDITY.toMillis());

    private final RabbitTemplate rabbit;

    public QueueEmailGateway(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void send(EmailRequest request) {
        rabbit.convertAndSend(EXCHANGE, ROUTING_KEY, request, message -> {
            message.getMessageProperties().setExpiration(EXPIRATION_MS);
            return message;
        });
    }
}
