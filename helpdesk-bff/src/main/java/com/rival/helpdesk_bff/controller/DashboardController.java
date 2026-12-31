package com.rival.helpdesk_bff.controller;

import com.rival.helpdesk_bff.client.ChatbotClient;
import com.rival.helpdesk_bff.client.UserClient;
import com.rival.helpdesk_bff.dto.DashboardResponseDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.UUID;

@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);
    private final UserClient userClient;
    private final ChatbotClient chatbotClient;

    public DashboardController(UserClient userClient, ChatbotClient chatbotClient) {
        this.userClient = userClient;
        this.chatbotClient = chatbotClient;
    }

    @GetMapping("/summary/{userId}")
    public ResponseEntity<DashboardResponseDTO> getDashboardSummary(
            @PathVariable UUID userId,
            @RequestHeader(value = "X-User-Id", required = false) UUID loggedUserId) {
        Object user = null;
        Object sessions = Collections.emptyList();

        // Usa sempre o usuario do login (cabecalho do gateway): o ID da rota podia ser o de outra pessoa
        if (loggedUserId != null) {
            try {
                user = userClient.getUserById(loggedUserId);
            } catch (Exception e) {
                log.warn("Nao foi possivel carregar dados do usuario {}: {}", loggedUserId, e.getMessage());
            }
        }

        try {
            sessions = chatbotClient.getActiveSessions();
        } catch (Exception e) {
            log.warn("Nao foi possivel carregar sessoes ativas do Chatbot API: {}", e.getMessage());
        }

        DashboardResponseDTO response = new DashboardResponseDTO(user, sessions);
        return ResponseEntity.ok(response);
    }

    // Uma falha chega ao painel como erro (ApiExceptionHandler): uma lista vazia faria as conversas sumirem da tela
    @GetMapping("/sessions")
    public ResponseEntity<Object> getSessions(
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean withTotal) {
        return ResponseEntity.ok(chatbotClient.getSessionPage(size, cursor, search, withTotal));
    }
}
