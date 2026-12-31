package com.rival.chatbot;

import com.rival.chatbot.controller.ChatController;
import com.rival.chatbot.controller.ChatHistoryController;
import com.rival.chatbot.controller.CustomerDataController;
import com.rival.chatbot.controller.FlowConfigController;
import com.rival.chatbot.domain.ChatMessageEntity;
import com.rival.chatbot.domain.CustomerDataEntity;
import com.rival.chatbot.domain.FlowConfigEntity;
import com.rival.chatbot.exception.GlobalExceptionHandler;
import com.rival.chatbot.repository.ChatMessageRepository;
import com.rival.chatbot.repository.CustomerDataRepository;
import com.rival.chatbot.repository.FlowConfigRepository;
import com.rival.chatbot.service.ChatAccessGuard;
import com.rival.chatbot.service.ChatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uma empresa não lê nem altera conversas e fluxos de outra. Usa banco H2 em memória. */
@DataJpaTest(properties = {
        // Ignora o application.yml: o config server aponta para o banco real
        "spring.config.location=optional:classpath:/nao-existe/",
        "spring.cloud.config.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@ContextConfiguration(classes = ChatTenantIsolationTests.TestApp.class)
class ChatTenantIsolationTests {

    @EntityScan(basePackageClasses = CustomerDataEntity.class)
    @EnableJpaRepositories(basePackageClasses = CustomerDataRepository.class)
    @Import({ChatAccessGuard.class, ChatController.class, ChatHistoryController.class,
            FlowConfigController.class, CustomerDataController.class})
    static class TestApp {
    }

    @MockBean private ChatService chatService;
    @Autowired private ChatMessageRepository messages;
    @Autowired private CustomerDataRepository customers;
    @Autowired private FlowConfigRepository flows;
    @Autowired private ChatController chatController;
    @Autowired private ChatHistoryController historyController;
    @Autowired private FlowConfigController flowController;
    @Autowired private CustomerDataController customerController;

    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID webSession = UUID.randomUUID();
    private final UUID phoneSession = UUID.nameUUIDFromBytes("5511999999999".getBytes());
    private MockMvc mvc;
    private UUID messageId;
    private UUID flowId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(chatController, historyController, flowController, customerController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        customer(webSession, "WEB");
        customer(phoneSession, "WHATSAPP");
        message(webSession, owner, "do site");
        messageId = message(phoneSession, owner, "do telefone");
        FlowConfigEntity flow = new FlowConfigEntity();
        flow.setTenantId(owner);
        flow.setChannel("WEB");
        flow.setName("Fluxo");
        flow.setFlowDataJson("original");
        flowId = flows.saveAndFlush(flow).getId();
    }

    private void customer(UUID session, String channel) {
        CustomerDataEntity customer = new CustomerDataEntity();
        customer.setSessionId(session);
        customer.setTenantId(owner);
        customer.setChannel(channel);
        customer.setUnreadCount(2);
        customer.setCustomData(new HashMap<>(Map.of("CIDADE", "Recife")));
        customers.saveAndFlush(customer);
    }

    private UUID message(UUID session, UUID tenant, String content) {
        ChatMessageEntity message = new ChatMessageEntity();
        message.setSessionId(session);
        message.setTenantId(tenant);
        message.setContent(content);
        message.setSenderType("USER");
        return messages.saveAndFlush(message).getId();
    }

    private ResultActions as(UUID tenant, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(tenant == null ? request : request.header("X-Tenant-Id", tenant));
    }

    private MockHttpServletRequestBuilder history(UUID session) {
        return get("/api/v1/chat/history/{id}", session);
    }

    private MockHttpServletRequestBuilder send(String path, UUID session, UUID tenant) {
        return post("/api/v1/chat/" + path).contentType(MediaType.APPLICATION_JSON).content(
                "{\"sessionId\":\"" + session + "\",\"tenantId\":\"" + tenant + "\",\"message\":\"oi\",\"channel\":\"WEB\"}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/chat/history/sessions", "/api/v1/customer-data"})
    void listasSaoSoDaEmpresa(String path) throws Exception {
        String size = path.endsWith("sessions") ? "$.length()" : "$.content.length()";
        as(null, get(path)).andExpect(status().isBadRequest());
        as(other, get(path)).andExpect(jsonPath(size).value(0));
        as(owner, get(path)).andExpect(jsonPath(size).value(2));
    }

    @Test
    void ultimaMensagemNaoVemDeOutraEmpresa() throws Exception {
        // O mesmo telefone pode falar com duas empresas e tem um único ID de conversa
        message(phoneSession, other, "segredo da outra");
        String body = as(owner, get("/api/v1/chat/history/sessions")).andReturn().getResponse().getContentAsString();
        assertThat(body).contains("do telefone").doesNotContain("segredo da outra");
        as(owner, history(phoneSession)).andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void historicoSemLoginSoParaConversasDoSite() throws Exception {
        as(null, history(webSession)).andExpect(jsonPath("$.content[0].content").value("do site"));
        as(null, history(phoneSession)).andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        as(null, history(UUID.randomUUID())).andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        assertThat(customers.findBySessionId(phoneSession).orElseThrow().getUnreadCount()).isEqualTo(2);
    }

    @Test
    void historicoNoPainelSoParaADona() throws Exception {
        as(other, history(phoneSession)).andExpect(jsonPath("$.content.length()").value(0));
        assertThat(customers.findBySessionId(phoneSession).orElseThrow().getUnreadCount()).isEqualTo(2);
        as(owner, history(phoneSession)).andExpect(jsonPath("$.content[0].content").value("do telefone"));
        assertThat(customers.findBySessionId(phoneSession).orElseThrow().getUnreadCount()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"send", "send-flow"})
    void envioSemLoginNaoEntraEmConversaAlheia(String path) throws Exception {
        as(null, send(path, phoneSession, owner)).andExpect(status().isForbidden());
        as(null, send(path, webSession, other)).andExpect(status().isForbidden());
        verifyNoInteractions(chatService);
        as(null, send(path, webSession, owner)).andExpect(status().isOk());
        as(null, send(path, UUID.randomUUID(), owner)).andExpect(status().isOk());
    }

    @Test
    void soADonaRespondeComoAtendente() throws Exception {
        as(null, send("send-agent", phoneSession, owner)).andExpect(status().isBadRequest());
        as(other, send("send-agent", phoneSession, owner)).andExpect(status().isForbidden());
        as(other, send("send-agent", phoneSession, other)).andExpect(status().isForbidden());
        verifyNoInteractions(chatService);
        as(owner, send("send-agent", phoneSession, owner)).andExpect(status().isOk());
        verify(chatService).processAgentMessage(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"send-agent-media,file", "send-image,image", "send-audio,file"})
    void soADonaEnviaArquivos(String route) throws Exception {
        String[] parts = route.split(",");
        for (UUID tenant : new UUID[]{owner, other}) {
            mvc.perform(multipart("/api/v1/chat/" + parts[0]).file(new MockMultipartFile(parts[1], "a.png", "image/png", new byte[]{1}))
                            .param("sessionId", phoneSession.toString()).param("tenantId", tenant.toString())
                            .header("X-Tenant-Id", other))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(chatService);
    }

    @Test
    void soADonaEditaApagaETrocaOModo() throws Exception {
        MockHttpServletRequestBuilder[] denied = {
                delete("/api/v1/chat/{id}", messageId),
                put("/api/v1/chat/{id}", messageId).contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"),
                put("/api/v1/chat/toggle-ai/{id}", phoneSession).contentType(MediaType.APPLICATION_JSON).content("{\"isAiActive\":false}")};
        for (MockHttpServletRequestBuilder request : denied) as(other, request).andExpect(status().isForbidden());
        as(null, delete("/api/v1/chat/{id}", messageId)).andExpect(status().isBadRequest());
        verifyNoInteractions(chatService);

        as(owner, delete("/api/v1/chat/{id}", messageId)).andExpect(status().isNoContent());
        as(owner, put("/api/v1/chat/{id}", messageId).contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}")).andExpect(status().isOk());
        as(owner, put("/api/v1/chat/toggle-ai/{id}", phoneSession).contentType(MediaType.APPLICATION_JSON).content("{\"isAiActive\":false}")).andExpect(status().isOk());
        verify(chatService).deleteMessage(messageId);
        verify(chatService).editMessage(messageId, "x");
        verify(chatService).toggleAiMode(phoneSession, false);
    }

    private MockHttpServletRequestBuilder saveFlow(String json) {
        return post("/api/v1/flow/save").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void fluxoSoDaPropriaEmpresa() throws Exception {
        String fields = "\"channel\":\"WEB\",\"name\":\"n\",\"active\":true,\"flowDataJson\":\"novo\"}";
        as(other, get("/api/v1/flow/{t}/WEB", owner)).andExpect(status().isForbidden());
        as(other, saveFlow("{\"tenantId\":\"" + owner + "\"," + fields)).andExpect(status().isForbidden());
        // Informar o ID de um fluxo alheio cria um fluxo novo em vez de sobrescrever
        as(other, saveFlow("{\"id\":\"" + flowId + "\"," + fields)).andExpect(status().isOk());
        assertThat(flows.findById(flowId).orElseThrow().getFlowDataJson()).isEqualTo("original");

        as(owner, saveFlow("{\"tenantId\":\"" + owner + "\"," + fields)).andExpect(status().isOk());
        as(owner, get("/api/v1/flow/{t}/WEB", owner)).andExpect(jsonPath("$.flowDataJson").value("novo"));
    }
}
