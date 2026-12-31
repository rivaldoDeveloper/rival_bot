package com.rival.chatbot.controller.whatsapp;

import com.rival.chatbot.domain.whatsapp.WhatsAppAccountEntity;
import com.rival.chatbot.service.whatsapp.WhatsAppAccountService;
import com.rival.chatbot.util.TenantGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/whatsapp/accounts")
@Tag(name = "WhatsApp Accounts", description = "Endpoints para gerenciamento local de metadados das contas de WhatsApp")
public class WhatsAppAccountController {

    private final WhatsAppAccountService service;

    public WhatsAppAccountController(WhatsAppAccountService service) {
        this.service = service;
    }

    @Operation(summary = "Salvar Conta Local", description = "Armazena ou atualiza no banco local os detalhes da instancia criada pela Evolution API.")
    @PostMapping
    public ResponseEntity<WhatsAppAccountEntity> registerOrUpdateAccount(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId,
            @Valid @RequestBody WhatsAppAccountEntity account) {
        WhatsAppAccountEntity saved = service.saveOrUpdateAccount(TenantGuard.require(tenantId), account);
        return ResponseEntity.status(HttpStatus.OK).body(saved);
    }

    @Operation(summary = "Listar Contas de WhatsApp", description = "Traz as contas da empresa logada, sem as chaves de acesso.")
    @GetMapping
    public ResponseEntity<List<WhatsAppAccountEntity>> listAccounts(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId) {
        return ResponseEntity.ok(service.getAccountsByTenant(TenantGuard.require(tenantId)));
    }
}