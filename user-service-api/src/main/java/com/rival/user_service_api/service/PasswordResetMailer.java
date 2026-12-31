package com.rival.user_service_api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

/** Pede ao email-service que envie o código, já fora da transação e sem prender a resposta. */
@Component
public class PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

    private final RestClient emailService;

    public PasswordResetMailer(@Value("${rival.email-service.url:http://localhost:8085}") String url) {
        SimpleClientHttpRequestFactory http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(3));
        http.setReadTimeout(Duration.ofSeconds(20));
        this.emailService = RestClient.builder().baseUrl(url).requestFactory(http).build();
    }

    @Async
    @TransactionalEventListener
    public void send(PasswordResetService.CodeIssued event) {
        try {
            emailService.post().uri("/api/internal/emails")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("type", "PASSWORD_RESET_CODE", "to", event.email(),
                            "userName", event.userName(), "payload", event.code()))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            // Sem o código no log: quem lê o log não pode trocar a senha de ninguém
            log.error("O email-service não enviou o código de recuperação de senha: {}", e.getMessage());
        }
    }
}
