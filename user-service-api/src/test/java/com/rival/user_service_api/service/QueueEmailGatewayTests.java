package com.rival.user_service_api.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rival.user_service_api.config.EmailQueueConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class QueueEmailGatewayTests {

    private final ApplicationContextRunner app = new ApplicationContextRunner()
            .withBean(RabbitTemplate.class, () -> mock(RabbitTemplate.class))
            .withUserConfiguration(EmailQueueConfig.class, QueueEmailGateway.class, HttpEmailGateway.class);

    @Test
    void aConfiguracaoEscolheEntreAFilaEOEnvioDireto() {
        app.run(context -> assertThat(context.getBean(EmailGateway.class)).isInstanceOf(HttpEmailGateway.class));
        app.withPropertyValues("rival.rabbitmq.enabled=true")
                .run(context -> assertThat(context.getBean(EmailGateway.class)).isInstanceOf(QueueEmailGateway.class));
    }

    @Test
    void publicaEmJsonComValidade() throws Exception {
        RabbitTemplate rabbit = spy(new RabbitTemplate());
        rabbit.setMessageConverter(new EmailQueueConfig().jsonMessageConverter());
        doNothing().when(rabbit).send(any(), any(), any(Message.class), any());

        new QueueEmailGateway(rabbit).send(new EmailGateway.EmailRequest("PASSWORD_RESET_CODE", "a@a.com", "Ana", "123456"));

        ArgumentCaptor<Message> sent = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).send(eq("rival.notification.exchange"), eq("rival.email.routing-key"), sent.capture(), any());
        assertThat(sent.getValue().getMessageProperties().getExpiration()).isEqualTo("600000");
        assertThat(new ObjectMapper().readValue(sent.getValue().getBody(), Map.class)).isEqualTo(Map.of(
                "type", "PASSWORD_RESET_CODE", "to", "a@a.com", "userName", "Ana", "payload", "123456"));
    }
}
