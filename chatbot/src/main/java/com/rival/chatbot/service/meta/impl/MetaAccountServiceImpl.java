package com.rival.chatbot.service.meta.impl;

import com.rival.chatbot.domain.meta.MetaAccountEntity;
import com.rival.chatbot.repository.meta.MetaAccountRepository;
import com.rival.chatbot.service.meta.MetaAccountService;
import com.rival.chatbot.util.TenantGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MetaAccountServiceImpl implements MetaAccountService {

    private final MetaAccountRepository repository;

    public MetaAccountServiceImpl(MetaAccountRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public MetaAccountEntity saveOrUpdateAccount(UUID tenantId, MetaAccountEntity account) {
        return repository.findByPageId(account.getPageId())
                .map(existing -> {
                    TenantGuard.requireOwner(existing.getTenantId(), tenantId);
                    existing.setPageAccessToken(account.getPageAccessToken());
                    existing.setVerifyToken(account.getVerifyToken());
                    existing.setPlatform(account.getPlatform());
                    return repository.save(existing);
                })
                .orElseGet(() -> {
                    // Sem ID, para nunca sobrescrever um registro existente
                    account.setId(null);
                    account.setTenantId(tenantId);
                    return repository.save(account);
                });
    }

    /* ========================================================================
     * MUDANÇA MULTI-TENANCY:
     * Retorna apenas as contas do Tenant indicado.
     * ======================================================================== */
    @Override
    @Transactional(readOnly = true)
    public List<MetaAccountEntity> getAccountsByTenant(UUID tenantId) {
        return repository.findByTenantId(tenantId);
    }

    @Override
    @Transactional
    public boolean deleteAccount(UUID tenantId, UUID id) {
        return repository.findByIdAndTenantId(id, tenantId).map(found -> {
            repository.delete(found);
            return true;
        }).orElse(false);
    }
}