package com.rival.chatbot.controller;

import com.rival.chatbot.domain.FlowConfigEntity;
import com.rival.chatbot.repository.FlowConfigRepository;
import com.rival.chatbot.util.TenantGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/flow")
@Tag(name = "Flow Config", description = "Endpoints para configuracao do construtor de fluxos visuais")
public class FlowConfigController {

    private final FlowConfigRepository flowConfigRepository;

    public FlowConfigController(FlowConfigRepository flowConfigRepository) {
        this.flowConfigRepository = flowConfigRepository;
    }

    /**
     * Endpoint para o Frontend salvar o fluxo desenhado no React Flow.
     * Recebe o JSON gerado pelos blocos e guarda no PostgreSQL.
     */
    @Operation(summary = "Salvar Fluxo Visual", description = "Salva o JSON gerado pelo React Flow no banco de dados.")
    @PostMapping("/save")
    public ResponseEntity<FlowConfigEntity> saveFlow(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID headerTenantId,
            @RequestBody FlowConfigEntity flowConfig) {
        UUID tenantId = TenantGuard.requireSame(flowConfig.getTenantId(), headerTenantId);
        // Requer criar o método List<FlowConfigEntity> findAllByTenantIdAndChannel(...) no Repository
        List<FlowConfigEntity> existingFlows = flowConfigRepository.findAllByTenantIdAndChannel(tenantId, flowConfig.getChannel());

        if (!existingFlows.isEmpty()) {
            // Atualiza a primeira linha encontrada
            FlowConfigEntity entityToUpdate = existingFlows.get(0);
            entityToUpdate.setFlowDataJson(flowConfig.getFlowDataJson());
            entityToUpdate.setName(flowConfig.getName());
            entityToUpdate.setActive(flowConfig.isActive());

            // Deleta as duplicatas fantasmas para evitar o loop
            if (existingFlows.size() > 1) {
                for (int i = 1; i < existingFlows.size(); i++) {
                    flowConfigRepository.delete(existingFlows.get(i));
                }
            }
            return ResponseEntity.ok(flowConfigRepository.save(entityToUpdate));
        }

        // Sem ID, para nunca sobrescrever um fluxo existente
        flowConfig.setId(null);
        flowConfig.setTenantId(tenantId);
        return ResponseEntity.ok(flowConfigRepository.save(flowConfig));
    }

    /**
     * Endpoint para o Frontend carregar o fluxo quando a tela do painel abrir.
     * Devolve o JSON exato para o React Flow montar os bloquinhos visuais.
     */
    @Operation(summary = "Carregar Fluxo Ativo", description = "Busca o JSON do fluxo visual atualmente ativo para um canal especifico.")
    @GetMapping("/{tenantId}/{channel}")
    public ResponseEntity<FlowConfigEntity> getActiveFlow(
            @PathVariable UUID tenantId,
            @PathVariable String channel,
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID headerTenantId) {
        TenantGuard.requireSame(tenantId, headerTenantId);
        return flowConfigRepository.findFirstByTenantIdAndChannel(tenantId, channel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}