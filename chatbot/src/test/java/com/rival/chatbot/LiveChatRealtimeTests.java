package com.rival.chatbot;

import com.rival.chatbot.config.WebSocketConfig;
import com.rival.chatbot.domain.ChatMessageEntity;
import com.rival.chatbot.domain.CustomerDataEntity;
import com.rival.chatbot.repository.ChatMessageRepository;
import com.rival.chatbot.repository.CustomerDataRepository;
import com.rival.chatbot.service.LiveChatNotifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.autoconfigure.websocket.servlet.WebSocketServletAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Servidor, banco (H2) e cliente STOMP reais, sem subir os serviços externos do chatbot. */
@SpringBootTest(
        classes = LiveChatRealtimeTests.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // Ignora o application.yml: o config server aponta para o banco real
        properties = {
                "spring.config.location=optional:classpath:/nao-existe/",
                "spring.cloud.config.enabled=false",
                "spring.datasource.url=jdbc:h2:mem:realtime",
                "spring.jpa.hibernate.ddl-auto=create-drop"
        })
class LiveChatRealtimeTests {

    @ImportAutoConfiguration({
            ServletWebServerFactoryAutoConfiguration.class, DispatcherServletAutoConfiguration.class,
            WebMvcAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class,
            JacksonAutoConfiguration.class, WebSocketServletAutoConfiguration.class,
            DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class
    })
    @EntityScan(basePackageClasses = CustomerDataEntity.class)
    @EnableJpaRepositories(basePackageClasses = CustomerDataRepository.class)
    @Import({WebSocketConfig.class, LiveChatNotifier.class})
    static class TestApp {}

    @LocalServerPort int port;
    @Autowired CustomerDataRepository customers;
    @Autowired ChatMessageRepository messages;
    @Autowired TransactionTemplate transaction;

    private final UUID tenant = UUID.randomUUID();
    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();
    private WebSocketStompClient client;
    private StompSession session;

    @BeforeEach
    void connect() throws Exception {
        client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new StringMessageConverter());
        session = client.connectAsync("ws://localhost:" + port + "/ws-chat/websocket", new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);
    }

    @AfterEach
    void disconnect() {
        client.stop();
    }

    private void subscribe(String destination) throws InterruptedException {
        session.subscribe(destination, new StompFrameHandler() {
            @Override public Type getPayloadType(StompHeaders headers) { return String.class; }
            @Override public void handleFrame(StompHeaders headers, Object payload) { received.add((String) payload); }
        });
        Thread.sleep(300); // o broker simples não confirma a inscrição
    }

    private String next() throws InterruptedException {
        return received.poll(3, TimeUnit.SECONDS);
    }

    private void drain() throws InterruptedException {
        while (received.poll(300, TimeUnit.MILLISECONDS) != null) { /* descarta */ }
    }

    private CustomerDataEntity customer(UUID tenantId) {
        CustomerDataEntity customer = new CustomerDataEntity();
        customer.setSessionId(UUID.randomUUID());
        customer.setTenantId(tenantId);
        return customer;
    }

    private ChatMessageEntity message() {
        ChatMessageEntity message = new ChatMessageEntity();
        message.setSessionId(UUID.randomUUID());
        message.setTenantId(tenant);
        message.setSenderType("USER");
        message.setContent("segredo");
        return message;
    }

    @Test
    void avisaQuandoOModoMuda() throws Exception {
        CustomerDataEntity saved = customers.save(customer(tenant));
        subscribe(LiveChatNotifier.TOPIC_PREFIX + tenant);
        transaction.executeWithoutResult(t -> {
            CustomerDataEntity c = customers.findBySessionId(saved.getSessionId()).orElseThrow();
            c.setIsAiActive(false);
            customers.save(c);
        });
        assertThat(next()).isEqualTo("changed");
    }

    @Test
    void avisaMensagemCriadaEApagadaSemOConteudo() throws Exception {
        subscribe(LiveChatNotifier.TOPIC_PREFIX + tenant);
        ChatMessageEntity saved = messages.save(message());
        assertThat(next()).isEqualTo("changed");
        drain();
        messages.deleteById(saved.getId());
        assertThat(next()).isEqualTo("changed");
    }

    @Test
    void soAvisaDepoisDoCommit() throws Exception {
        subscribe(LiveChatNotifier.TOPIC_PREFIX + tenant);
        transaction.executeWithoutResult(t -> {
            messages.saveAndFlush(message());
            assertThat(poll()).isNull();
        });
        assertThat(next()).isEqualTo("changed");
        drain();
        transaction.executeWithoutResult(t -> {
            messages.saveAndFlush(message());
            t.setRollbackOnly();
        });
        assertThat(poll()).isNull();
    }

    @Test
    void naoAvisaOutraEmpresa() throws Exception {
        subscribe(LiveChatNotifier.TOPIC_PREFIX + tenant);
        customers.save(customer(UUID.randomUUID()));
        assertThat(poll()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/topic/**", "/topic/sessions/*", "/topic/sessions/", "/topic/outro"})
    void recusaCuringasEOutrosTopicos(String destination) throws Exception {
        subscribe(destination);
        assertThat(session.isConnected()).isFalse();
        customers.save(customer(tenant));
        assertThat(poll()).isNull();
    }

    @Test
    void recusaEnviosDeClientes() throws Exception {
        session.send(LiveChatNotifier.TOPIC_PREFIX + tenant, "changed");
        Thread.sleep(300);
        assertThat(session.isConnected()).isFalse();
    }

    private String poll() {
        try {
            return received.poll(500, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
