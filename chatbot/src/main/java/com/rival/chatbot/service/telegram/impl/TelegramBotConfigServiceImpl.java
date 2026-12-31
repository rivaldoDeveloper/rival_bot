package com.rival.chatbot.service.telegram.impl;

import com.rival.chatbot.domain.telegram.TelegramBotConfigEntity;
import com.rival.chatbot.repository.telegram.TelegramBotConfigRepository;
import com.rival.chatbot.service.telegram.TelegramBotConfigService;
import com.rival.chatbot.util.TenantGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TelegramBotConfigServiceImpl implements TelegramBotConfigService {

    private final TelegramBotConfigRepository repository;

    public TelegramBotConfigServiceImpl(TelegramBotConfigRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public TelegramBotConfigEntity saveOrUpdateBot(UUID tenantId, TelegramBotConfigEntity botConfig) {
        return repository.findByBotUsername(botConfig.getBotUsername())
                .map(existing -> {
                    TenantGuard.requireOwner(existing.getTenantId(), tenantId);
                    existing.setBotToken(botConfig.getBotToken());
                    existing.setActive(botConfig.isActive());
                    return repository.save(existing);
                })
                .orElseGet(() -> {
                    // Sem ID, para nunca sobrescrever um registro existente
                    botConfig.setId(null);
                    botConfig.setTenantId(tenantId);
                    return repository.save(botConfig);
                });
    }

    /* ========================================================================
     * MUDANÇA MULTI-TENANCY:
     * Retorna a lista de bots filtrada pelo tenant.
     * ======================================================================== */
    @Override
    @Transactional(readOnly = true)
    public List<TelegramBotConfigEntity> getBotsByTenant(UUID tenantId) {
        return repository.findByTenantId(tenantId);
    }

    @Override
    @Transactional
    public boolean deleteBot(UUID tenantId, UUID id) {
        return repository.findByIdAndTenantId(id, tenantId).map(found -> {
            repository.delete(found);
            return true;
        }).orElse(false);
    }
}