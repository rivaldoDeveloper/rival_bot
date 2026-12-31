package com.rival.chatbot.domain;

import java.util.UUID;

/** Uma mensagem ou os dados de uma conversa desta empresa mudaram. */
public record LiveChatChangedEvent(UUID tenantId) {}
