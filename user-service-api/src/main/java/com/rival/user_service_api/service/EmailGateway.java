package com.rival.user_service_api.service;

/** Entrega um pedido de e-mail ao email-service. */
public interface EmailGateway {

    /** Campos iguais aos do EmailEventDTO do email-service */
    record EmailRequest(String type, String to, String userName, String payload) {}

    void send(EmailRequest request);
}
