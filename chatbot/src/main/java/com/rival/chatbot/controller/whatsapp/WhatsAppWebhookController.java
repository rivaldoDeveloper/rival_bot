package com.rival.chatbot.controller.whatsapp;

import com.rival.chatbot.service.whatsapp.WhatsAppWebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/whatsapp/webhook")
@Tag(name = "WhatsApp Webhooks (Dual: Meta Oficial & Evolution)", description = "Receptor de eventos da Cloud API Oficial da Meta e da Evolution API")
@SuppressWarnings({"rawtypes", "unchecked"})
public class WhatsAppWebhookController {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);
    private final WhatsAppWebhookService webhookService;

    @Value("${whatsapp.api.verify-token:meu_token_secreto_123}")
    private String verifyToken;

    public WhatsAppWebhookController(WhatsAppWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    /**
     * 1. VALIDAÇÃO OFICIAL DO WEBHOOK DA META (Mark Zuckerberg / Cloud API)
     * Quando você coloca a URL no painel Meta Developers, a Meta chama este GET.
     */
    @Operation(summary = "Validar Webhook Oficial da Meta", description = "Valida o hub.verify_token exigido pelo Meta App Dashboard.")
    @GetMapping
    public ResponseEntity verifyMetaWebhook(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {

        if ("subscribe".equals(mode) && verifyToken.equals(token)) {
            log.info("Webhook Oficial do WhatsApp Cloud API (Meta) verificado com sucesso!");
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Token de verificacao invalido");
    }

    /**
     * 2. RECEBIMENTO DE MENSAGENS DA API OFICIAL DA META (50.000+ clientes, Zero RAM)
     */
    @Operation(summary = "Receber Mensagens da Meta Cloud API Oficial", description = "Recebe eventos de todas as contas oficiais do WhatsApp Cloud API.")
    @PostMapping
    public ResponseEntity receiveOfficialMetaWebhook(@RequestBody Map payload) {
        log.info("Evento recebido da WhatsApp Cloud API Oficial da Meta");
        webhookService.processWebhookPayload("META_OFFICIAL", payload);
        return ResponseEntity.ok("EVENT_RECEIVED");
    }

    /**
     * 3. RECEBIMENTO DE MENSAGENS DA EVOLUTION API (QR Code / Baileys)
     */
    @Operation(summary = "Receber Eventos da Evolution API", description = "Endpoint chamado pela Evolution API com o nome da instancia na URL.")
    @PostMapping("/{instanceName}")
    public ResponseEntity receiveEvolutionWebhook(
            @PathVariable String instanceName,
            @RequestBody Map payload) {
        webhookService.processWebhookPayload(instanceName, payload);
        return ResponseEntity.ok().build();
    }
}