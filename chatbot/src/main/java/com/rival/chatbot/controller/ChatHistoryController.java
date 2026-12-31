package com.rival.chatbot.controller;

import com.rival.chatbot.domain.ChatMessageEntity;
import com.rival.chatbot.domain.CustomerDataEntity;
import com.rival.chatbot.dto.SessionPageDTO;
import com.rival.chatbot.repository.ChatMessageRepository;
import com.rival.chatbot.repository.CustomerDataRepository;
import com.rival.chatbot.service.ChatAccessGuard;
import com.rival.chatbot.util.SessionCursor;
import com.rival.chatbot.util.TenantGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/chat/history")
@Tag(name = "Chat History", description = "Endpoints para consulta do historico de conversas")
public class ChatHistoryController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ChatMessageRepository chatMessageRepository;
    private final CustomerDataRepository customerDataRepository;

    public ChatHistoryController(ChatMessageRepository chatMessageRepository, CustomerDataRepository customerDataRepository) {
        this.chatMessageRepository = chatMessageRepository;
        this.customerDataRepository = customerDataRepository;
    }

    @Operation(summary = "Historico da Sessao", description = "Recupera todas as mensagens de uma sessao especifica com paginacao.")
    @GetMapping("/{sessionId}")
    @Transactional
    public ResponseEntity<Page<ChatMessageEntity>> getHistoryBySessionId(
            @PathVariable UUID sessionId,
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {

        Pageable pageable = PageRequest.of(Math.max(page, 0), limit(size), Sort.by("createdAt").descending());
        CustomerDataEntity customer = customerDataRepository.findBySessionId(sessionId).orElse(null);

        // Sem empresa no cabeçalho é o widget do site, que só pode ler conversas do próprio site
        UUID allowedTenant = tenantId;
        if (allowedTenant == null) {
            if (customer == null || !ChatAccessGuard.isPublic(customer)) {
                return ResponseEntity.ok(Page.empty(pageable));
            }
            allowedTenant = customer.getTenantId();
        }

        // Só a leitura no painel zera as não lidas: o widget consulta sem parar e apagaria o aviso do atendente
        if (tenantId != null && customer != null && tenantId.equals(customer.getTenantId())
                && customer.getUnreadCount() != null && customer.getUnreadCount() > 0) {
            customer.setUnreadCount(0);
            customerDataRepository.save(customer);
        }
        return ResponseEntity.ok(chatMessageRepository.findBySessionIdAndTenantId(sessionId, allowedTenant, pageable));
    }

    @Operation(summary = "Sessoes Ativas", description = "Lista as conversas mais recentes da empresa (no maximo 100).")
    @GetMapping("/sessions")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> getActiveSessions(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId) {
        List<CustomerDataEntity> customers =
                customerDataRepository.findFirstSessions(TenantGuard.require(tenantId), "", Limit.of(MAX_PAGE_SIZE));
        return ResponseEntity.ok(toSessions(tenantId, customers));
    }

    @Operation(summary = "Sessoes Ativas (paginado)", description = "Pagina de conversas, da mais recente para a mais antiga.")
    @GetMapping("/sessions/page")
    @Transactional(readOnly = true)
    public ResponseEntity<SessionPageDTO> getSessionPage(
            @RequestHeader(value = "X-Tenant-Id", required = false) UUID tenantId,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "false") boolean withTotal) {

        TenantGuard.require(tenantId);
        String term = search.trim();
        int pageSize = limit(size);
        Limit oneMore = Limit.of(pageSize + 1); // a conversa a mais só diz se existe outra página

        List<CustomerDataEntity> found;
        if (cursor == null || cursor.isBlank()) {
            found = customerDataRepository.findFirstSessions(tenantId, term, oneMore);
        } else {
            SessionCursor after = SessionCursor.parse(cursor);
            found = customerDataRepository.findSessionsAfter(tenantId, term, after.updatedAt(), after.id(), oneMore);
        }

        boolean hasMore = found.size() > pageSize;
        List<CustomerDataEntity> customers = hasMore ? found.subList(0, pageSize) : found;
        return ResponseEntity.ok(new SessionPageDTO(
                toSessions(tenantId, customers),
                hasMore ? SessionCursor.of(customers.get(pageSize - 1)).toString() : null,
                customerDataRepository.sumUnread(tenantId, ""),
                withTotal ? customerDataRepository.countSessions(tenantId, term) : null));
    }

    private static int limit(int size) {
        return Math.clamp(size, 1, MAX_PAGE_SIZE);
    }

    private List<Map<String, Object>> toSessions(UUID tenantId, List<CustomerDataEntity> customers) {
        if (customers.isEmpty()) return List.of();
        List<UUID> sessionIds = customers.stream().map(CustomerDataEntity::getSessionId).toList();
        Map<UUID, String> lastMessages = chatMessageRepository.findLatestMessages(tenantId, sessionIds).stream()
                .collect(Collectors.toMap(ChatMessageEntity::getSessionId, ChatMessageEntity::getContent, (first, second) -> first));
        return customers.stream()
                .map(customer -> getStringObjectMap(customer, lastMessages.getOrDefault(customer.getSessionId(), "Sessão iniciada")))
                .toList();
    }

    private static Map<String, Object> getStringObjectMap(CustomerDataEntity customer, String lastMsgText) {
        Map<String, Object> dto = new HashMap<>(10);
        dto.put("sessionId", customer.getSessionId());
        dto.put("tenantId", customer.getTenantId());
        String displayName = customer.getName();

        if (displayName != null && displayName.contains("(")) {
            int start = displayName.indexOf("(");
            int end = displayName.indexOf(")");
            if (end > start) {
                displayName = displayName.substring(start + 1, end).trim();
            }
        }
        String channel = customer.getChannel() != null ? customer.getChannel() : "WEB";
        if (displayName == null || displayName.isBlank()) {
            if ("WEB".equalsIgnoreCase(channel)) {
                displayName = "Visitante Web " + customer.getSessionId().toString().substring(0, 4);
            } else {
                displayName = "Cliente " + customer.getSessionId().toString().substring(0, 5);
            }
        }
        dto.put("phoneNumber", displayName);
        dto.put("lastMessage", lastMsgText);
        dto.put("unread", customer.getUnreadCount() != null ? customer.getUnreadCount() : 0);
        dto.put("isAiActive", customer.getIsAiActive() != null ? customer.getIsAiActive() : true);
        dto.put("channel", channel);
        dto.put("customData", customer.getCustomData());
        return dto;
    }
}