package com.rival.chatbot;

import com.rival.chatbot.controller.meta.MetaAccountController;
import com.rival.chatbot.controller.telegram.TelegramBotConfigController;
import com.rival.chatbot.controller.whatsapp.EvolutionInstanceController;
import com.rival.chatbot.controller.whatsapp.WhatsAppAccountController;
import com.rival.chatbot.domain.NlpIntentEntity;
import com.rival.chatbot.domain.meta.MetaAccountEntity;
import com.rival.chatbot.domain.telegram.TelegramBotConfigEntity;
import com.rival.chatbot.domain.whatsapp.WhatsAppAccountEntity;
import com.rival.chatbot.exception.GlobalExceptionHandler;
import com.rival.chatbot.repository.NlpIntentRepository;
import com.rival.chatbot.repository.meta.MetaAccountRepository;
import com.rival.chatbot.repository.telegram.TelegramBotConfigRepository;
import com.rival.chatbot.repository.whatsapp.WhatsAppAccountRepository;
import com.rival.chatbot.service.meta.impl.MetaAccountServiceImpl;
import com.rival.chatbot.service.telegram.impl.TelegramBotConfigServiceImpl;
import com.rival.chatbot.service.whatsapp.impl.EvolutionInstanceServiceImpl;
import com.rival.chatbot.service.whatsapp.impl.WhatsAppAccountServiceImpl;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uma empresa não vê nem altera os canais de outra. Banco H2 e Evolution API falsa. */
@DataJpaTest(properties = {
        // Ignora o application.yml: o config server aponta para o banco real
        "spring.config.location=optional:classpath:/nao-existe/",
        "spring.cloud.config.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "evolution.api.global-apikey=chave-global",
        "evolution.webhook.base-url=http://localhost"
})
@ContextConfiguration(classes = ChannelTenantIsolationTests.TestApp.class)
class ChannelTenantIsolationTests {

    @EntityScan(basePackageClasses = NlpIntentEntity.class)
    @EnableJpaRepositories(basePackageClasses = NlpIntentRepository.class)
    @Import({MetaAccountServiceImpl.class, TelegramBotConfigServiceImpl.class, WhatsAppAccountServiceImpl.class,
            EvolutionInstanceServiceImpl.class, MetaAccountController.class, TelegramBotConfigController.class,
            WhatsAppAccountController.class, EvolutionInstanceController.class})
    static class TestApp {
    }

    private static final List<String> evolutionCalls = new CopyOnWriteArrayList<>();
    private static HttpServer evolution;

    @DynamicPropertySource
    static void startEvolution(DynamicPropertyRegistry registry) throws Exception {
        evolution = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        evolution.createContext("/", exchange -> {
            evolutionCalls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            byte[] body = "[{\"name\":\"tenant_dona\",\"connectionStatus\":\"open\"}]".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        evolution.start();
        registry.add("evolution.api.url", () -> "http://localhost:" + evolution.getAddress().getPort());
    }

    @AfterAll
    static void stopEvolution() {
        evolution.stop(0);
    }

    @Autowired private MetaAccountRepository metaRepository;
    @Autowired private TelegramBotConfigRepository telegramRepository;
    @Autowired private WhatsAppAccountRepository whatsAppRepository;
    @Autowired private MetaAccountController metaController;
    @Autowired private TelegramBotConfigController telegramController;
    @Autowired private WhatsAppAccountController whatsAppController;
    @Autowired private EvolutionInstanceController evolutionController;

    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private MockMvc mvc;
    private UUID metaId;
    private UUID botId;
    private UUID whatsAppId;

    @BeforeEach
    void setUp() {
        evolutionCalls.clear();
        mvc = MockMvcBuilders.standaloneSetup(metaController, telegramController, whatsAppController, evolutionController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        MetaAccountEntity meta = new MetaAccountEntity();
        meta.setTenantId(owner);
        meta.setPageId("pagina");
        meta.setPageAccessToken("token-dona");
        meta.setVerifyToken("v");
        metaId = metaRepository.saveAndFlush(meta).getId();

        TelegramBotConfigEntity bot = new TelegramBotConfigEntity();
        bot.setTenantId(owner);
        bot.setBotUsername("robo");
        bot.setBotToken("token-dona");
        botId = telegramRepository.saveAndFlush(bot).getId();

        WhatsAppAccountEntity whatsApp = new WhatsAppAccountEntity();
        whatsApp.setTenantId(owner);
        whatsApp.setInstanceName("tenant_dona");
        whatsApp.setEvolutionApiKey("chave-dona");
        whatsAppId = whatsAppRepository.saveAndFlush(whatsApp).getId();
    }

    private String deletePath(String channel) {
        return channel.equals("meta") ? "/api/v1/meta/accounts/" + metaId : "/api/v1/telegram/bots/" + botId;
    }

    private boolean exists(String channel) {
        return channel.equals("meta") ? metaRepository.findById(metaId).isPresent() : telegramRepository.findById(botId).isPresent();
    }

    @ParameterizedTest
    @CsvSource({"meta", "telegram"})
    void soADonaExcluiOCanal(String channel) throws Exception {
        mvc.perform(delete(deletePath(channel))).andExpect(status().isBadRequest());
        mvc.perform(delete(deletePath(channel)).header("X-Tenant-Id", other)).andExpect(status().isNotFound());
        assertThat(exists(channel)).isTrue();
        mvc.perform(delete(deletePath(channel)).header("X-Tenant-Id", owner)).andExpect(status().isNoContent());
        assertThat(exists(channel)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"/api/v1/meta/accounts", "/api/v1/telegram/bots", "/api/v1/whatsapp/accounts"})
    void listaSomenteOsCanaisDaEmpresa(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isBadRequest());
        mvc.perform(get(path).header("X-Tenant-Id", other)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(path).header("X-Tenant-Id", owner)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void chavesDoWhatsAppNaoSaemNaResposta() throws Exception {
        mvc.perform(get("/api/v1/whatsapp/accounts").header("X-Tenant-Id", owner))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("chave-dona"))));
        mvc.perform(post("/api/v1/whatsapp/accounts").header("X-Tenant-Id", owner).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"instanceName\":\"tenant_dona\",\"evolutionApiKey\":\"chave-nova\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("chave-nova"))));
        assertThat(whatsAppRepository.findById(whatsAppId).orElseThrow().getEvolutionApiKey()).isEqualTo("chave-nova");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/api/v1/meta/accounts     | {\"pageId\":\"pagina\",\"pageAccessToken\":\"x\",\"verifyToken\":\"x\"}",
            "/api/v1/telegram/bots     | {\"botUsername\":\"robo\",\"botToken\":\"x\"}",
            "/api/v1/whatsapp/accounts | {\"instanceName\":\"tenant_dona\",\"evolutionApiKey\":\"x\"}"})
    void outraEmpresaNaoAssumeOCanal(String path, String body) throws Exception {
        mvc.perform(post(path).header("X-Tenant-Id", other).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        assertThat(metaRepository.findById(metaId).orElseThrow().getPageAccessToken()).isEqualTo("token-dona");
        assertThat(telegramRepository.findById(botId).orElseThrow().getBotToken()).isEqualTo("token-dona");
        assertThat(whatsAppRepository.findById(whatsAppId).orElseThrow().getEvolutionApiKey()).isEqualTo("chave-dona");
    }

    @Test
    void idEEmpresaEnviadosNoCorpoSaoIgnorados() throws Exception {
        mvc.perform(post("/api/v1/meta/accounts").header("X-Tenant-Id", other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"" + metaId + "\",\"tenantId\":\"" + owner + "\",\"pageId\":\"nova\",\"pageAccessToken\":\"x\",\"verifyToken\":\"x\"}"))
                .andExpect(status().isOk());
        assertThat(metaRepository.findById(metaId).orElseThrow().getPageId()).isEqualTo("pagina");
        assertThat(metaRepository.findByPageId("nova").orElseThrow().getTenantId()).isEqualTo(other);
    }

    @ParameterizedTest
    @CsvSource({"POST,/create?tenantId=ID", "GET,/qr/ID", "GET,/status/ID", "GET,/status?tenantId=ID",
            "POST,/activate-bot?tenantId=ID", "DELETE,/logout/ID", "POST,/pairing-code?tenantId=ID&phoneNumber=5511999999999"})
    void instanciaDeOutraEmpresaEhRecusada(String method, String path) throws Exception {
        String url = "/api/v1/whatsapp/instances" + path.replace("ID", owner.toString());
        mvc.perform(request(HttpMethod.valueOf(method), url).header("X-Tenant-Id", other)).andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.valueOf(method), url)).andExpect(status().isBadRequest());
        assertThat(evolutionCalls).isEmpty();
        assertThat(whatsAppRepository.findById(whatsAppId)).isPresent();
    }

    @Test
    void desconectarSemContaNaoDerrubaAsOutrasEmpresas() throws Exception {
        mvc.perform(delete("/api/v1/whatsapp/instances/logout/{id}", other).header("X-Tenant-Id", other))
                .andExpect(status().isOk());
        assertThat(evolutionCalls).isEmpty();
        assertThat(whatsAppRepository.findById(whatsAppId)).isPresent();
    }

    @Test
    void donaConsultaEDesconectaAPropriaConta() throws Exception {
        mvc.perform(get("/api/v1/whatsapp/instances/status/{id}", owner).header("X-Tenant-Id", owner))
                .andExpect(jsonPath("$.connected").value(true));
        mvc.perform(delete("/api/v1/whatsapp/instances/logout/{id}", owner).header("X-Tenant-Id", owner))
                .andExpect(status().isOk());
        assertThat(evolutionCalls).contains("DELETE /instance/logout/tenant_dona");
        assertThat(whatsAppRepository.findById(whatsAppId)).isEmpty();
    }
}
