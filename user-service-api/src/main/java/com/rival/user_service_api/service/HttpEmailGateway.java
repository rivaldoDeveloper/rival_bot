package com.rival.user_service_api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Chamada direta, para rodar sem RabbitMQ (por exemplo, na IDE). */
@Component
@ConditionalOnProperty(name = "rival.rabbitmq.enabled", havingValue = "false", matchIfMissing = true)
public class HttpEmailGateway implements EmailGateway {

    private final RestClient emailService;

    public HttpEmailGateway(@Value("${rival.email-service.url:http://localhost:8085}") String url) {
        SimpleClientHttpRequestFactory http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(3));
        http.setReadTimeout(Duration.ofSeconds(20));
        this.emailService = RestClient.builder().baseUrl(url).requestFactory(http).build();
    }

    @Override
    public void send(EmailRequest request) {
        emailService.post().uri("/api/internal/emails")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve().toBodilessEntity();
    }
}
