package com.rival.user_service_api.exception;

/** A requisição tenta usar dados de outra empresa ou de outro utilizador. */
public class AccessDeniedToResourceException extends RuntimeException {

    public AccessDeniedToResourceException(String message) {
        super(message);
    }
}
