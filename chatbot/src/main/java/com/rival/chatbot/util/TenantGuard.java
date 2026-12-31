package com.rival.chatbot.util;

import com.rival.chatbot.exception.TenantAccessDeniedException;

import java.util.UUID;

/** Confere a empresa da requisição. O gateway preenche o X-Tenant-Id a partir do login. */
public final class TenantGuard {

    private TenantGuard() {}

    public static UUID require(UUID headerTenantId) {
        if (headerTenantId == null) {
            throw new IllegalArgumentException("O identificador do Tenant (X-Tenant-Id) é obrigatório.");
        }
        return headerTenantId;
    }

    /** Usado nas rotas que também recebem a empresa no endereço. */
    public static UUID requireSame(UUID requestedTenantId, UUID headerTenantId) {
        UUID tenantId = require(headerTenantId);
        if (requestedTenantId != null && !requestedTenantId.equals(tenantId)) {
            throw new TenantAccessDeniedException("Acesso negado: estes dados pertencem a outra empresa.");
        }
        return tenantId;
    }

    /** Impede assumir, ao salvar, uma conta que já é de outra empresa. */
    public static void requireOwner(UUID ownerTenantId, UUID tenantId) {
        if (!tenantId.equals(ownerTenantId)) {
            throw new IllegalStateException("Esta conta já está conectada em outra empresa.");
        }
    }
}
