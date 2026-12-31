package com.rival.chatbot.domain;

import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Publica um evento sempre que uma mensagem ou conversa é gravada.
 * Fica nas entidades para cobrir todos os canais (site, WhatsApp, Telegram, Meta) sem repetir código.
 */
public class LiveChatEntityListener {

    private final ApplicationEventPublisher publisher;

    public LiveChatEntityListener(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @PostPersist
    @PostUpdate
    @PostRemove
    public void onChange(Object entity) {
        if (entity instanceof ChatMessageEntity message) {
            publisher.publishEvent(new LiveChatChangedEvent(message.getTenantId()));
        } else if (entity instanceof CustomerDataEntity customer) {
            publisher.publishEvent(new LiveChatChangedEvent(customer.getTenantId()));
        }
    }
}
