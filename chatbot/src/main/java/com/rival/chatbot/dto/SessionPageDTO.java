package com.rival.chatbot.dto;

import java.util.List;
import java.util.Map;

/**
 * Uma página de conversas.
 *
 * @param nextCursor  onde continuar; null quando não há mais
 * @param unreadTotal não lidas de todas as conversas, não só desta página
 * @param total       total de conversas; só vem quando pedido, porque obriga a contar todas
 */
public record SessionPageDTO(List<Map<String, Object>> sessions, String nextCursor, long unreadTotal, Long total) {}
