package com.rival.chatbot.service.meta;

import com.rival.chatbot.domain.meta.MetaAccountEntity;
import java.util.List;
import java.util.UUID;

public interface MetaAccountService {

    MetaAccountEntity saveOrUpdateAccount(UUID tenantId, MetaAccountEntity account);

    // MÉTODOS ADICIONADOS PARA ISOLAMENTO POR USUÁRIO/TENANT
    List<MetaAccountEntity> getAccountsByTenant(UUID tenantId);

    /** Devolve false quando o registro nao existe ou pertence a outra empresa. */
    boolean deleteAccount(UUID tenantId, UUID id);
}