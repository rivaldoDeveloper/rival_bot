package com.rival.chatbot.service.whatsapp;

import com.rival.chatbot.domain.whatsapp.WhatsAppAccountEntity;
import java.util.List;
import java.util.UUID;

public interface WhatsAppAccountService {
    WhatsAppAccountEntity saveOrUpdateAccount(UUID tenantId, WhatsAppAccountEntity account);
    List<WhatsAppAccountEntity> getAccountsByTenant(UUID tenantId);
}