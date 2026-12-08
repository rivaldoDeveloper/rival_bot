package com.rival.email_service.service;

import com.rival.email_service.config.DynamicMailProperties;
import com.rival.email_service.dto.EmailEventDTO;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Service
public class EmailDispatchService {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatchService.class);

    private final DynamicMailSenderFactory senderFactory;
    private final DynamicMailProperties mailProps;
    private final TemplateEngine templateEngine;

    public EmailDispatchService(DynamicMailSenderFactory senderFactory,
                                DynamicMailProperties mailProps,
                                TemplateEngine templateEngine) {
        this.senderFactory = senderFactory;
        this.mailProps = mailProps;
        this.templateEngine = templateEngine;
    }

    public void sendEmail(EmailEventDTO event) {
        try {
            JavaMailSender mailSender = senderFactory.createSender();
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            Context ctx = new Context();
            ctx.setVariable("userName", event.userName());
            ctx.setVariable("payload", event.payload());

            String subject;
            String htmlBody;

            if (event.type() == com.rival.email_service.enums.EmailEventType.ACCOUNT_CONFIRMATION) {
                subject = "Confirme sua conta no RivalChat";
                htmlBody = templateEngine.process("account-confirmation", ctx);
            } else {
                subject = "Seu código de alteração de senha - RivalChat";
                htmlBody = templateEngine.process("password-reset-code", ctx);
            }

            helper.setFrom(new InternetAddress(mailProps.getFromAddress(), mailProps.getFromName()));
            helper.setTo(event.to());
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);
            log.info(">> [EmailService] E-mail [{}] enviado com sucesso para {}", event.type(), event.to());
        } catch (Exception e) {
            log.error(">> [EmailService] Erro ao enviar e-mail para {}: {}", event.to(), e.getMessage(), e);
            throw new RuntimeException("Falha no envio SMTP", e);
        }
    }
}