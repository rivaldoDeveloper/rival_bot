package com.rival.email_service.service;

import com.rival.email_service.config.DynamicMailProperties;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

import java.util.Properties;

@Component
public class DynamicMailSenderFactory {

    private final DynamicMailProperties mailProps;

    public DynamicMailSenderFactory(DynamicMailProperties mailProps) {
        this.mailProps = mailProps;
    }

    /**
     * Hoje monta com as configs do Gmail vindas do Config Server.
     * No futuro Dashboard Admin, basta buscar as credenciais ativas da tabela smtp_settings aqui!
     */
    public JavaMailSender createSender() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(mailProps.getHost());
        mailSender.setPort(mailProps.getPort());
        mailSender.setUsername(mailProps.getUsername());
        mailSender.setPassword(mailProps.getPassword() != null ? mailProps.getPassword().replace(" ", "") : "");
        mailSender.setDefaultEncoding("UTF-8");

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", String.valueOf(mailProps.isAuth()));
        props.put("mail.smtp.starttls.enable", String.valueOf(mailProps.isStarttls()));
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "5000");
        props.put("mail.smtp.writetimeout", "5000");

        return mailSender;
    }
}