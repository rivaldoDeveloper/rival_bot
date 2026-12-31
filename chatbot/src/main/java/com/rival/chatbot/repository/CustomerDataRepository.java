package com.rival.chatbot.repository;

import com.rival.chatbot.domain.CustomerDataEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerDataRepository extends JpaRepository<CustomerDataEntity, UUID> {

    Optional<CustomerDataEntity> findBySessionId(UUID sessionId);

    Optional<CustomerDataEntity> findBySessionIdAndTenantId(UUID sessionId, UUID tenantId);

    /** Conversas reais da empresa (sem as do simulador), com pesquisa opcional. */
    String REAL_SESSIONS = "c.tenantId = :tenantId AND (c.channel IS NULL OR c.channel <> 'TEST') " +
            "AND (c.externalId IS NULL OR LOWER(c.externalId) NOT LIKE 'sim_%') " +
            "AND (:search = '' OR LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(COALESCE(c.externalId, '')) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "OR LOWER(COALESCE(c.channel, '')) LIKE LOWER(CONCAT('%', :search, '%'))) ";
    String NEWEST_FIRST = "ORDER BY c.updatedAt DESC, c.id DESC";

    // Devolvem List e não Page: a Page faria um COUNT de todas as conversas a cada consulta
    @Query("SELECT c FROM CustomerDataEntity c WHERE " + REAL_SESSIONS + NEWEST_FIRST)
    List<CustomerDataEntity> findFirstSessions(@Param("tenantId") UUID tenantId, @Param("search") String search, Limit limit);

    /** Continua a partir da última conversa vista: custa o mesmo na página 2 ou na 2000, ao contrário do OFFSET. */
    @Query("SELECT c FROM CustomerDataEntity c WHERE " + REAL_SESSIONS +
            "AND (c.updatedAt < :updatedAt OR (c.updatedAt = :updatedAt AND c.id < :id)) " + NEWEST_FIRST)
    List<CustomerDataEntity> findSessionsAfter(@Param("tenantId") UUID tenantId, @Param("search") String search,
                                               @Param("updatedAt") LocalDateTime updatedAt, @Param("id") UUID id, Limit limit);

    @Query("SELECT COALESCE(SUM(c.unreadCount), 0) FROM CustomerDataEntity c WHERE c.unreadCount > 0 AND " + REAL_SESSIONS)
    long sumUnread(@Param("tenantId") UUID tenantId, @Param("search") String search);

    @Query("SELECT COUNT(c) FROM CustomerDataEntity c WHERE " + REAL_SESSIONS)
    long countSessions(@Param("tenantId") UUID tenantId, @Param("search") String search);

    @Query("SELECT c FROM CustomerDataEntity c WHERE " +
            "SIZE(c.customData) > 0 AND " +
            "(c.externalId IS NULL OR LOWER(c.externalId) NOT LIKE 'sim_%') AND " +
            "(:search IS NULL OR :search = '' OR " +
            "LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(COALESCE(c.externalId, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(COALESCE(c.channel, '')) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<CustomerDataEntity> searchCustomers(@Param("search") String search, Pageable pageable);

    @Query("SELECT c FROM CustomerDataEntity c WHERE c.tenantId = :tenantId AND " +
            "SIZE(c.customData) > 0 AND " +
            "(c.externalId IS NULL OR LOWER(c.externalId) NOT LIKE 'sim_%') AND " +
            "(:search IS NULL OR :search = '' OR " +
            "LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(COALESCE(c.externalId, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(COALESCE(c.channel, '')) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<CustomerDataEntity> searchCustomersByTenant(@Param("tenantId") UUID tenantId, @Param("search") String search, Pageable pageable);
}