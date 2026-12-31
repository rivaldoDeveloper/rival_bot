package com.rival.chatbot.controller.meta;

import com.rival.chatbot.domain.meta.MetaAccountEntity;
import com.rival.chatbot.service.meta.MetaAccountService;
import com.rival.chatbot.util.TenantGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/meta/accounts")
@Tag(name = "Meta Accounts", description = "Endpoints para gerenciamento de contas do Facebook Messenger e Instagram")
public class MetaAccountController {

    private final MetaAccountService service;

    public MetaAccountController(MetaAccountService service) {
        this.service = service;
    }

    @Operation(summary = "Registrar/Atualizar Conta", description = "Adiciona uma nova conta da Meta ou atualiza uma existente (Page ID, Tokens).")
    @PostMapping
    public ResponseEntity<MetaAccountEntity> registerOrUpdateAccount(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId,
            @RequestBody MetaAccountEntity account) {

        /* ========================================================================
         * MUDANÇA MULTI-TENANCY:
         * Atribui o TenantId do header para salvar a conta do Facebook/Instagram.
         * ======================================================================== */
        MetaAccountEntity saved = service.saveOrUpdateAccount(TenantGuard.require(tenantId), account);
        return ResponseEntity.status(HttpStatus.OK).body(saved);
    }

    /* ========================================================================
     * MUDANÇA MULTI-TENANCY:
     * Traz exclusivamente as contas do Facebook/Instagram do Tenant atual.
     * ======================================================================== */
    @Operation(summary = "Listar Contas", description = "Retorna a lista de todas as contas da Meta cadastradas no sistema.")
    @GetMapping
    public ResponseEntity<List<MetaAccountEntity>> listAccounts(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId) {

        return ResponseEntity.ok(service.getAccountsByTenant(TenantGuard.require(tenantId)));
    }

    @Operation(summary = "Deletar Conta", description = "Remove uma conta especifica da Meta do banco de dados.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAccount(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId,
            @PathVariable UUID id) {
        boolean deleted = service.deleteAccount(TenantGuard.require(tenantId), id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}