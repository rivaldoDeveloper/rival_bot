package com.rival.chatbot.repository;

import com.rival.chatbot.domain.ChatMessageEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, UUID> {

    // Método legado mantido para compatibilidade
    List<ChatMessageEntity> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);

    // Método paginado: busca as mensagens de uma sessão ordenadas por data de criação
    Page<ChatMessageEntity> findBySessionIdAndTenantId(UUID sessionId, UUID tenantId, Pageable pageable);

    boolean existsByIdAndTenantId(UUID id, UUID tenantId);

    // SOLUÇÃO DO N+1: Query otimizada para PostgreSQL que traz APENAS a última mensagem de cada sessão
    @Query("SELECT c FROM ChatMessageEntity c WHERE c.tenantId = :tenantId AND c.createdAt = " +
            "(SELECT MAX(c2.createdAt) FROM ChatMessageEntity c2 WHERE c2.sessionId = c.sessionId AND c2.tenantId = :tenantId)")
    List<ChatMessageEntity> findLatestMessagesPerSession(@Param("tenantId") UUID tenantId);
}