package com.rival.user_service_api.util;

import com.rival.user_service_api.exception.AccessDeniedToResourceException;

import java.util.UUID;

/** Confere empresa e utilizador da requisição. O gateway preenche os cabeçalhos a partir do login. */
public final class AccessGuard {

    private AccessGuard() {}

    public static UUID requireTenant(UUID loggedTenantId) {
        if (loggedTenantId == null) throw denied();
        return loggedTenantId;
    }

    public static UUID requireSameTenant(UUID requestedTenantId, UUID loggedTenantId) {
        if (!requireTenant(loggedTenantId).equals(requestedTenantId)) throw denied();
        return loggedTenantId;
    }

    public static void requireSameUser(UUID requestedUserId, UUID loggedUserId) {
        if (loggedUserId == null || !loggedUserId.equals(requestedUserId)) throw denied();
    }

    private static AccessDeniedToResourceException denied() {
        return new AccessDeniedToResourceException("Acesso negado: só é possível usar os dados da própria conta.");
    }
}
