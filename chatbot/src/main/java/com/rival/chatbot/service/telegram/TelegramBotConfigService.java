package com.rival.chatbot.service.telegram;

import com.rival.chatbot.domain.telegram.TelegramBotConfigEntity;
import java.util.List;
import java.util.UUID;

public interface TelegramBotConfigService {

    TelegramBotConfigEntity saveOrUpdateBot(UUID tenantId, TelegramBotConfigEntity botConfig);

    /* ========================================================================
     * MÉTODO ADICIONADO PARA RESOLVER O ERRO DE COMPILAÇÃO:
     * Permite ao controller buscar robôs filtrados por Tenant
     * ======================================================================== */
    List<TelegramBotConfigEntity> getBotsByTenant(UUID tenantId);

    /** Devolve false quando o registro nao existe ou pertence a outra empresa. */
    boolean deleteBot(UUID tenantId, UUID id);
}