package com.rival.user_service_api.exception;

/** Pedido que o utilizador pode corrigir. A mensagem é mostrada na tela. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
