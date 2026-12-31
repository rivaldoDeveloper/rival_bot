package com.rival.chatbot.service.whatsapp.impl;

import com.rival.chatbot.domain.whatsapp.WhatsAppAccountEntity;
import com.rival.chatbot.repository.whatsapp.WhatsAppAccountRepository;
import com.rival.chatbot.service.whatsapp.WhatsAppAccountService;
import com.rival.chatbot.util.TenantGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class WhatsAppAccountServiceImpl implements WhatsAppAccountService {

    private final WhatsAppAccountRepository repository;

    public WhatsAppAccountServiceImpl(WhatsAppAccountRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public WhatsAppAccountEntity saveOrUpdateAccount(UUID tenantId, WhatsAppAccountEntity account) {
        return repository.findByInstanceName(account.getInstanceName())
                .map(existing -> {
                    TenantGuard.requireOwner(existing.getTenantId(), tenantId);
                    // Atualizado com os novos campos da Evolution API
                    existing.setEvolutionApiKey(account.getEvolutionApiKey());
                    existing.setDisplayPhoneNumber(account.getDisplayPhoneNumber());
                    return repository.save(existing);
                })
                .orElseGet(() -> {
                    // Sem ID, para nunca sobrescrever um registro existente
                    account.setId(null);
                    account.setTenantId(tenantId);
                    return repository.save(account);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public List<WhatsAppAccountEntity> getAccountsByTenant(UUID tenantId) {
        return repository.findByTenantId(tenantId);
    }
}