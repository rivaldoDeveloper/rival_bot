package com.rival.chatbot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rival.chatbot.controller.ChatHistoryController;
import com.rival.chatbot.domain.ChatMessageEntity;
import com.rival.chatbot.domain.CustomerDataEntity;
import com.rival.chatbot.exception.GlobalExceptionHandler;
import com.rival.chatbot.repository.CustomerDataRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A lista de conversas custa o mesmo com 10 ou com milhares de clientes. Usa banco H2 em memória. */
@DataJpaTest(properties = {
        // Ignora o application.yml: o config server aponta para o banco real
        "spring.config.location=optional:classpath:/nao-existe/",
        "spring.cloud.config.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@ContextConfiguration(classes = SessionPageTests.TestApp.class)
class SessionPageTests {

    @EntityScan(basePackageClasses = CustomerDataEntity.class)
    @EnableJpaRepositories(basePackageClasses = CustomerDataRepository.class)
    @Import(ChatHistoryController.class)
    static class TestApp {
    }

    private static final String PAGE = "/api/v1/chat/history/sessions/page";

    @Autowired private ChatHistoryController controller;
    @Autowired private EntityManager entityManager;
    @Autowired private EntityManagerFactory entityManagerFactory;

    private final UUID tenant = UUID.randomUUID();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private CustomerDataEntity customer(UUID owner, String name, String channel, String externalId, int unread) {
        CustomerDataEntity customer = new CustomerDataEntity();
        customer.setSessionId(UUID.randomUUID());
        customer.setTenantId(owner);
        customer.setName(name);
        customer.setChannel(channel);
        customer.setExternalId(externalId);
        customer.setUnreadCount(unread);
        customer.setCustomData(new HashMap<>(Map.of("CIDADE", "Recife")));
        entityManager.persist(customer);
        ChatMessageEntity message = new ChatMessageEntity();
        message.setSessionId(customer.getSessionId());
        message.setTenantId(owner);
        message.setSenderType("USER");
        message.setContent("mensagem de " + name);
        entityManager.persist(message);
        return customer;
    }

    private void customers(int count) {
        for (int i = 0; i < count; i++) customer(tenant, "Cliente " + i, "WHATSAPP", "55" + i, 1);
        flush();
    }

    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }

    private JsonNode page(MockHttpServletRequestBuilder request) throws Exception {
        return new ObjectMapper().readTree(mvc.perform(request.header("X-Tenant-Id", tenant))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    @Test
    void percorreTodasAsPaginasSemRepetirNemPular() throws Exception {
        customers(25);
        // Mesma data em todas: o ID desempata
        entityManager.createQuery("UPDATE CustomerDataEntity c SET c.updatedAt = :now")
                .setParameter("now", java.time.LocalDateTime.of(2026, 1, 1, 10, 0)).executeUpdate();
        List<String> seen = new ArrayList<>();
        String cursor = "";
        int pages = 0;
        while (cursor != null) {
            JsonNode page = page(get(PAGE).param("size", "10").param("cursor", cursor));
            page.get("sessions").forEach(s -> {
                seen.add(s.get("phoneNumber").asText());
                assertThat(s.get("lastMessage").asText()).isEqualTo("mensagem de " + s.get("phoneNumber").asText());
            });
            assertThat(page.get("unreadTotal").asInt()).isEqualTo(25);
            assertThat(page.get("total").isNull()).isTrue();
            cursor = page.get("nextCursor").textValue();
            pages++;
        }
        assertThat(pages).isEqualTo(3);
        assertThat(seen).hasSize(25);
        assertThat(new HashSet<>(seen)).hasSize(25);
    }

    @Test
    void oNumeroDeConsultasNaoCresceComAEmpresa() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        customers(60);
        statistics.clear();
        page(get(PAGE));
        long small = statistics.getPrepareStatementCount();
        entityManager.clear();
        customers(1940);
        statistics.clear();
        long start = System.nanoTime();
        JsonNode page = page(get(PAGE));
        System.out.printf("DEPOIS conversas=%d consultas=%d ms=%d bytes=%d%n", page.get("sessions").size(),
                statistics.getPrepareStatementCount(), (System.nanoTime() - start) / 1_000_000, page.toString().length());
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(small).isLessThanOrEqualTo(5);
        assertThat(page.get("sessions")).hasSize(50);
        assertThat(page(get(PAGE).param("size", "999999")).get("sessions")).hasSize(100);
        assertThat(page(get(PAGE).param("size", "-1").param("withTotal", "true")).get("total").asInt()).isEqualTo(2000);
        assertThat(page(get("/api/v1/chat/history/sessions"))).hasSize(100);
    }

    @Test
    void ignoraSimulacoesEOutrasEmpresasEPesquisa() throws Exception {
        customer(tenant, "Ana", "WEB", null, 2);
        customer(tenant, "Bia", null, "5581", 0);
        customer(tenant, "Teste", "TEST", null, 9);
        customer(tenant, "Simulada", "WEB", "SIM_1", 9);
        customer(UUID.randomUUID(), "Ana de outra", "WEB", null, 9);
        flush();
        JsonNode all = page(get(PAGE).param("withTotal", "true"));
        assertThat(all.get("total").asInt()).isEqualTo(2);
        assertThat(all.get("unreadTotal").asInt()).isEqualTo(2);
        assertThat(page(get(PAGE).param("search", " ANA ")).get("sessions")).hasSize(1);
        assertThat(page(get(PAGE).param("search", "5581")).get("sessions").get(0).get("phoneNumber").asText()).isEqualTo("Bia");
        assertThat(page(get(PAGE).param("search", "nada")).get("sessions")).isEmpty();
    }

    @Test
    void recusaPedidosInvalidos() throws Exception {
        mvc.perform(get(PAGE)).andExpect(status().isBadRequest());
        for (String cursor : List.of("x", "x_y", "2026-01-01T10:00_y")) {
            mvc.perform(get(PAGE).param("cursor", cursor).header("X-Tenant-Id", tenant)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void soAEmpresaZeraAsNaoLidas() throws Exception {
        CustomerDataEntity customer = customer(tenant, "Ana", "WEB", null, 2);
        flush();
        String history = "/api/v1/chat/history/" + customer.getSessionId();
        mvc.perform(get(history)).andExpect(status().isOk()); // o visitante, no widget
        assertThat(page(get(PAGE)).get("unreadTotal").asInt()).isEqualTo(2);
        page(get(history));
        assertThat(page(get(PAGE)).get("unreadTotal").asInt()).isZero();
    }
}
