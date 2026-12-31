package com.rival.helpdesk_bff.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@FeignClient(name = "chatbot-api", url = "${services.chatbot-url}")
public interface ChatbotClient {

    // Lista as conversas ativas no momento
    @GetMapping("/api/v1/chat/history/sessions")
    Object getActiveSessions();

    // Uma pagina de conversas; parametros nulos nao sao enviados
    @GetMapping("/api/v1/chat/history/sessions/page")
    Object getSessionPage(@RequestParam("size") int size,
                          @RequestParam(value = "cursor", required = false) String cursor,
                          @RequestParam(value = "search", required = false) String search,
                          @RequestParam("withTotal") boolean withTotal);

    // Traz o histórico de mensagens de uma sessão específica
    @GetMapping("/api/v1/chat/history/{sessionId}")
    Object getSessionHistory(@PathVariable("sessionId") UUID sessionId,
                             @RequestParam(value = "page", defaultValue = "0") int page,
                             @RequestParam(value = "size", defaultValue = "50") int size);
}