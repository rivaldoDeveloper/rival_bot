package com.rival.chatbot.service;

import com.rival.chatbot.domain.CustomerDataEntity;
import com.rival.chatbot.exception.TenantAccessDeniedException;
import com.rival.chatbot.repository.ChatMessageRepository;
import com.rival.chatbot.repository.CustomerDataRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Confere de qual empresa é a conversa ou a mensagem antes de cada operação do chat. */
@Component
public class ChatAccessGuard {

    private final ChatMessageRepository messages;
    private final CustomerDataRepository customers;

    public ChatAccessGuard(ChatMessageRepository messages, CustomerDataRepository customers) {
        this.messages = messages;
        this.customers = customers;
    }

    /**
     * O widget do site não tem login: quem conhece o ID aleatório da conversa é o visitante.
     * Nos outros canais o ID é calculado do telefone ou perfil, logo pode ser descoberto.
     */
    public static boolean isPublic(CustomerDataEntity customer) {
        return "WEB".equalsIgnoreCase(customer.getChannel());
    }

    /** Envio sem login: não pode entrar numa conversa de outro canal nem de outra empresa. */
    public void requirePublicSession(UUID sessionId, UUID tenantId) {
        customers.findBySessionId(sessionId).ifPresent(customer -> {
            if (!isPublic(customer)) throw denied();
            requireTenant(customer, tenantId);
        });
    }

    /** Envio pelo painel: uma conversa ainda sem cadastro é permitida. */
    public void requireNotFromOtherTenant(UUID sessionId, UUID tenantId) {
        customers.findBySessionId(sessionId).ifPresent(customer -> requireTenant(customer, tenantId));
    }

    public void requireSession(UUID sessionId, UUID tenantId) {
        if (customers.findBySessionIdAndTenantId(sessionId, tenantId).isEmpty()) throw denied();
    }

    public void requireMessage(UUID messageId, UUID tenantId) {
        if (!messages.existsByIdAndTenantId(messageId, tenantId)) throw denied();
    }

    private static void requireTenant(CustomerDataEntity customer, UUID tenantId) {
        if (!customer.getTenantId().equals(tenantId)) throw denied();
    }

    private static TenantAccessDeniedException denied() {
        return new TenantAccessDeniedException("Conversa ou mensagem não encontrada nesta empresa.");
    }
}
