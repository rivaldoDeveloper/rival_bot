package com.rival.chatbot.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@EntityListeners(LiveChatEntityListener.class)
@Table(name = "customer_data", indexes = {
        @Index(name = "idx_customer_session", columnList = "sessionId"),
        @Index(name = "idx_customer_tenant_updated", columnList = "tenantId, updatedAt DESC"),
        @Index(name = "idx_customer_tenant_unread", columnList = "tenantId, unread_count"),
        @Index(name = "idx_customer_channel_ext", columnList = "channel, externalId")
})
public class CustomerDataEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID sessionId;

    @Column(nullable = false)
    private UUID tenantId;

    private String name;
    private String cpf;
    private String email;
    private String address;
    private String neighborhood;
    private String city;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "current_node_id")
    private String currentNodeId;

    @Column(length = 20)
    private String channel;

    @Column(name = "external_id")
    private String externalId;

    @Column(name = "unread_count")
    private Integer unreadCount;

    @Column(name = "is_ai_active")
    private Boolean isAiActive = true;

    // Carrega os dados de uma pagina de clientes numa consulta so, em vez de uma por cliente
    @BatchSize(size = 100)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "customer_custom_data", joinColumns = @JoinColumn(name = "customer_id"))
    @MapKeyColumn(name = "field_key")
    @Column(name = "field_value", columnDefinition = "TEXT")
    private Map<String, String> customData = new HashMap<>();

    public CustomerDataEntity() {}

    @PrePersist
    @PreUpdate
    public void onUpdate() { this.updatedAt = LocalDateTime.now(); }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public UUID getTenantId() { return tenantId; }
    public void setTenantId(UUID tenantId) { this.tenantId = tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getNeighborhood() { return neighborhood; }
    public void setNeighborhood(String neighborhood) { this.neighborhood = neighborhood; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getCurrentNodeId() { return currentNodeId; }
    public void setCurrentNodeId(String currentNodeId) { this.currentNodeId = currentNodeId; }
    public Integer getUnreadCount() { return unreadCount; }
    public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public Boolean getIsAiActive() { return isAiActive; }
    public void setIsAiActive(Boolean isAiActive) { this.isAiActive = isAiActive; }
    public Map<String, String> getCustomData() { return customData; }
    public void setCustomData(Map<String, String> customData) { this.customData = customData; }
}