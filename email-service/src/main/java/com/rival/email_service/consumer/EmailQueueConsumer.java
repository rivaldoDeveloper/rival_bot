package com.rival.email_service.consumer;

import com.rival.email_service.dto.EmailEventDTO;
import com.rival.email_service.service.EmailDispatchService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class EmailQueueConsumer {

    private final EmailDispatchService emailDispatchService;

    public EmailQueueConsumer(EmailDispatchService emailDispatchService) {
        this.emailDispatchService = emailDispatchService;
    }

    @RabbitListener(queues = "${rival.rabbitmq.queue}")
    public void onEmailEvent(EmailEventDTO event) {
        emailDispatchService.sendEmail(event);
    }
}