package com.rival.helpdesk_bff.exception;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** Erros do pedido (4xx) seguem como vieram; servico fora do ar ou lento vira 503, que o painel tenta de novo. */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<Map<String, String>> handleServiceFailure(FeignException e) {
        if (e.status() >= 400 && e.status() < 500) {
            return ResponseEntity.status(e.status()).body(Map.of("error", "Pedido recusado."));
        }
        log.warn("Servico interno indisponivel: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "2")
                .body(Map.of("error", "Servico temporariamente indisponivel."));
    }
}
