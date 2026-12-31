package com.rival.chatbot.exception;

/** A requisição tenta usar dados de uma empresa diferente da empresa do login. */
public class TenantAccessDeniedException extends RuntimeException {

    public TenantAccessDeniedException(String message) {
        super(message);
    }
}
