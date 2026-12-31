package com.rival.email_service.controller;

import com.rival.email_service.dto.EmailEventDTO;
import com.rival.email_service.service.EmailDispatchService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Envio direto, para quem não usa a fila. Só para os outros serviços: não expor no gateway. */
@RestController
@RequestMapping("/api/internal/emails")
public class InternalEmailController {

    private final EmailDispatchService emailDispatchService;

    public InternalEmailController(EmailDispatchService emailDispatchService) {
        this.emailDispatchService = emailDispatchService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@RequestBody EmailEventDTO event) {
        emailDispatchService.sendEmail(event);
    }
}
