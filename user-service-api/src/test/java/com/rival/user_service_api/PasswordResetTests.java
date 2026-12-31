package com.rival.user_service_api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rival.user_service_api.entity.TenantEntity;
import com.rival.user_service_api.entity.UserEntity;
import com.rival.user_service_api.repository.TenantRepository;
import com.rival.user_service_api.repository.UserRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.net.InetSocketAddress;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Recuperação de senha do pedido HTTP ao e-mail. Banco H2 em memória e email-service falso. */
@SpringBootTest(properties = {
        // Ignora o application.yaml: o config server aponta para o banco real
        "spring.config.location=optional:classpath:/nao-existe/",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:reset;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "stripe.api-key=teste", "stripe.webhook-secret=teste",
        "stripe.success-url=http://localhost", "stripe.cancel-url=http://localhost"
})
@AutoConfigureMockMvc
class PasswordResetTests {

    private static final BlockingQueue<JsonNode> MAILBOX = new LinkedBlockingQueue<>();
    private static final HttpServer EMAIL_SERVICE = startEmailService();

    private static HttpServer startEmailService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/api/internal/emails", exchange -> {
                JsonNode mail = new ObjectMapper().readTree(exchange.getRequestBody());
                boolean fails = mail.path("to").asText().startsWith("falha");
                exchange.sendResponseHeaders(fails ? 500 : 204, -1);
                exchange.close();
                MAILBOX.add(mail);
            });
            server.start();
            return server;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("rival.email-service.url", () -> "http://localhost:" + EMAIL_SERVICE.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        EMAIL_SERVICE.stop(0);
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private TenantRepository tenants;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    private String email;

    @BeforeEach
    void setUp() {
        MAILBOX.clear();
        email = createUser("maria");
    }

    private String createUser(String prefix) {
        String address = prefix + UUID.randomUUID() + "@exemplo.com";
        TenantEntity tenant = tenants.save(new TenantEntity("Loja", UUID.randomUUID().toString().substring(0, 12)));
        users.save(new UserEntity("Maria", address, encoder.encode("antiga"), tenant));
        return address;
    }

    private record Reply(int status, String message) {}

    private Reply call(String path, Map<String, String> body) throws Exception {
        var response = mvc.perform(post("/api/auth" + path).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return new Reply(response.getStatus(), json.readTree(response.getContentAsString()).path("message").asText());
    }

    private Reply forgot(String address) throws Exception {
        return call("/password/forgot", Map.of("email", address));
    }

    private Reply reset(String code, String password) throws Exception {
        return call("/password/reset", Map.of("email", email, "code", code, "newPassword", password));
    }

    private int login(String password) throws Exception {
        return call("/login", Map.of("email", email, "password", password)).status();
    }

    private String receiveCode() throws Exception {
        JsonNode mail = MAILBOX.poll(5, TimeUnit.SECONDS);
        assertThat(mail).as("e-mail enviado").isNotNull();
        assertThat(mail.get("type").asText()).isEqualTo("PASSWORD_RESET_CODE");
        assertThat(mail.get("to").asText()).isEqualTo(email);
        assertThat(mail.get("userName").asText()).isEqualTo("Maria");
        return mail.get("payload").asText();
    }

    private void assertNoMail() throws Exception {
        assertThat(MAILBOX.poll(400, TimeUnit.MILLISECONDS)).isNull();
    }

    /** Faz de conta que o tempo passou */
    private void rewind(String column, long seconds) {
        UUID id = users.findByEmail(email).orElseThrow().getId();
        Instant value = jdbc.queryForObject("select " + column + " from tb_password_reset where user_id = ?", Timestamp.class, id).toInstant();
        jdbc.update("update tb_password_reset set " + column + " = ? where user_id = ?", Timestamp.from(value.minusSeconds(seconds)), id);
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    @Test
    void trocaASenhaComOCodigoRecebidoUmaUnicaVez() throws Exception {
        assertThat(forgot(email).status()).isEqualTo(200);
        String code = receiveCode();
        assertThat(code).matches("\\d{6}");
        assertThat(jdbc.queryForList("select code_hash from tb_password_reset", String.class)).doesNotContain(code);

        assertThat(reset(code, "nova-senha").status()).isEqualTo(200);
        assertThat(login("nova-senha")).isEqualTo(200);
        assertThat(login("antiga")).isEqualTo(401);
        assertThat(reset(code, "outra-senha").status()).isEqualTo(400);
        assertThat(login("nova-senha")).isEqualTo(200);
    }

    @Test
    void recusaAMesmaSenhaSemGastarOCodigo() throws Exception {
        forgot(email);
        String code = receiveCode();
        // Com o código errado não diz nada sobre a senha
        assertThat(reset(wrong(code), "antiga").message()).contains("Código inválido");
        for (int i = 0; i < 6; i++) {
            assertThat(reset(code, "antiga")).isEqualTo(new Reply(400, "A nova senha precisa ser diferente da atual."));
        }
        assertThat(reset(code, "nova-senha").status()).isEqualTo(200);
        assertThat(login("nova-senha")).isEqualTo(200);
    }

    private Reply change(String current, String next) throws Exception {
        UserEntity user = users.findByEmail(email).orElseThrow();
        UUID tenant = jdbc.queryForObject("select tenant_id from tb_user where id = ?", UUID.class, user.getId());
        var response = mvc.perform(put("/api/tenants/" + tenant + "/users/" + user.getId() + "/password")
                .header("X-Tenant-Id", tenant).header("X-User-Id", user.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("currentPassword", current, "newPassword", next)))).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return new Reply(response.getStatus(), json.readTree(response.getContentAsString()).path("message").asText());
    }

    @Test
    void naoAceitaVoltarParaUmaSenhaAntiga() throws Exception {
        Reply refused = new Reply(400, "Você já usou esta senha antes. Escolha uma nova.");
        assertThat(change("antiga", "segunda").status()).isEqualTo(200);
        assertThat(change("segunda", "antiga")).isEqualTo(refused);
        assertThat(change("segunda", "terceira").status()).isEqualTo(200);
        assertThat(change("terceira", "antiga")).isEqualTo(refused);

        // Vale também na recuperação por e-mail, que alimenta o mesmo histórico
        forgot(email);
        String code = receiveCode();
        assertThat(reset(code, "segunda")).isEqualTo(refused);
        assertThat(reset(code, "quarta-senha").status()).isEqualTo(200);
        assertThat(change("quarta-senha", "terceira")).isEqualTo(refused);
        assertThat(login("quarta-senha")).isEqualTo(200);
    }

    @Test
    void lembraAsUltimasDezSenhas() throws Exception {
        String current = "antiga";
        for (int i = 1; i <= 11; i++) {
            assertThat(change(current, "senha-" + i).status()).isEqualTo(200);
            current = "senha-" + i;
        }
        UUID id = users.findByEmail(email).orElseThrow().getId();
        assertThat(jdbc.queryForObject("select count(*) from tb_password_history where user_id = ?", Integer.class, id)).isEqualTo(10);
        assertThat(change(current, "senha-1").status()).isEqualTo(400);
        assertThat(change(current, "antiga").status()).isEqualTo(200);
    }

    @Test
    void naoRevelaSeOEmailExiste() throws Exception {
        assertThat(forgot("ninguem@exemplo.com")).isEqualTo(forgot(email));
        receiveCode();
        assertNoMail();
        Reply unknown = call("/password/reset", Map.of("email", "ninguem@exemplo.com", "code", "123456", "newPassword", "nova-senha"));
        assertThat(unknown).isEqualTo(reset("abcdef", "nova-senha"));
        assertThat(unknown.status()).isEqualTo(400);
        assertThat(call("/login", Map.of("email", "ninguem@exemplo.com", "password", "x")))
                .isEqualTo(call("/login", Map.of("email", email, "password", "x")));
    }

    @Test
    void bloqueiaOCodigoDepoisDeCincoErros() throws Exception {
        forgot(email);
        String code = receiveCode();
        for (int i = 0; i < 5; i++) assertThat(reset(wrong(code), "nova-senha").status()).isEqualTo(400);
        assertThat(reset(code, "nova-senha").status()).isEqualTo(400);
        assertThat(login("antiga")).isEqualTo(200);
    }

    @Test
    void tentativasSimultaneasNaoFuramOLimite() throws Exception {
        forgot(email);
        String code = receiveCode();
        IntStream.range(0, 12).parallel().forEach(i -> {
            try {
                reset(wrong(code), "nova-senha");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        UUID id = users.findByEmail(email).orElseThrow().getId();
        assertThat(jdbc.queryForObject("select attempts from tb_password_reset where user_id = ?", Integer.class, id)).isEqualTo(5);
        assertThat(reset(code, "nova-senha").status()).isEqualTo(400);
    }

    @Test
    void oCodigoVenceEmDezMinutos() throws Exception {
        forgot(email);
        String code = receiveCode();
        rewind("sent_at", 601);
        assertThat(reset(code, "nova-senha").status()).isEqualTo(400);
    }

    @Test
    void esperaUmMinutoEntreCodigosELimitaPorHora() throws Exception {
        forgot(email);
        String first = receiveCode();
        forgot(email);
        assertNoMail();

        String last = first;
        for (int i = 0; i < 4; i++) {
            rewind("sent_at", 61);
            forgot(email);
            last = receiveCode();
        }
        rewind("sent_at", 61);
        forgot(email);
        assertNoMail();

        rewind("window_start", 3600);
        forgot(email);
        String afterAnHour = receiveCode();
        // Só o último código enviado vale
        if (!last.equals(afterAnHour)) assertThat(reset(last, "nova-senha").status()).isEqualTo(400);
        assertThat(reset(afterAnHour, "nova-senha").status()).isEqualTo(200);
    }

    @Test
    void validaOsCamposEToleraFalhaNoEnvio() throws Exception {
        assertThat(forgot(" ")).isEqualTo(new Reply(400, "Informe o e-mail."));
        assertThat(reset("123456", "123").message()).contains("6 caracteres");
        assertThat(reset("123456", "é".repeat(37)).message()).contains("longa demais");
        assertThat(forgot(createUser("falha")).status()).isEqualTo(200);
        assertThat(MAILBOX.poll(5, TimeUnit.SECONDS)).isNotNull();
    }
}
