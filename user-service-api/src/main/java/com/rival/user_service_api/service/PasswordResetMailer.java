package com.rival.user_service_api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Pede o envio do código, já fora da transação e sem prender a resposta. */
@Component
public class PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

    private final EmailGateway emails;

    public PasswordResetMailer(EmailGateway emails) {
        this.emails = emails;
    }

    @Async
    @TransactionalEventListener
    public void send(PasswordResetService.CodeIssued event) {
        try {
            emails.send(new EmailGateway.EmailRequest("PASSWORD_RESET_CODE", event.email(), event.userName(), event.code()));
        } catch (RuntimeException e) {
            // Sem o código no log: quem lê o log não pode trocar a senha de ninguém
            log.error("O pedido do código de recuperação de senha não foi entregue: {}", e.getMessage());
        }
    }
}
