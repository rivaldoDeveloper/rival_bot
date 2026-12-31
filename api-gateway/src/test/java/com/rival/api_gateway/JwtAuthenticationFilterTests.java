package com.rival.api_gateway;

import com.rival.api_gateway.config.JwtAuthenticationFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTests {

    private static final String SECRET = "segredo-usado-somente-nos-testes-do-gateway";
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
    private HttpStatus status;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(filter, "secret", SECRET);
    }

    /** Devolve os cabeçalhos que chegam ao serviço, ou null se o gateway bloqueou. */
    private HttpHeaders call(String path, String token) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest
                .method(HttpMethod.GET, URI.create("http://gateway" + path))
                .header("X-Tenant-Id", "empresa-forjada").header("X-User-Id", "usuario-forjado");
        if (token != null) request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<HttpHeaders> forwarded = new AtomicReference<>();
        filter.filter(exchange, next -> {
            forwarded.set(next.getRequest().getHeaders());
            return Mono.empty();
        }).block();
        status = (HttpStatus) exchange.getResponse().getStatusCode();
        return forwarded.get();
    }

    private String token(String tenantId) {
        return Jwts.builder().subject("maria@exemplo.com").claim("tenantId", tenantId).claim("userId", "u1")
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/login", "/api/v1/chat/send", "/api/v1/chat/send-flow",
            "/api/v1/chat/history/11111111-2222-3333-4444-555555555555", "/api/v1/files/upload",
            "/api/v1/nlp/training/fetch-json", "/api/v1/whatsapp/webhook", "/api/v1/whatsapp/webhook/tenant_1",
            "/api/v1/meta/webhook", "/api/payments/webhook", "/ws-chat/websocket"})
    void rotaPublicaPassaSemConfiarNaEmpresaInformada(String path) {
        HttpHeaders headers = call(path, null);
        assertThat(headers).isNotNull();
        assertThat(headers.containsKey("X-Tenant-Id")).isFalse();
        assertThat(headers.containsKey("X-User-Id")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/chat/history/sessions", "/api/v1/chat/history/sessions/", "/api/v1/chat/send-agent",
            "/api/v1/chat/send-agent-media", "/api/v1/chat/send-image", "/api/v1/chat/send-audio",
            "/api/v1/flow/11111111-2222-3333-4444-555555555555/webhook", "/api/v1/files/delete", "/api/bff/dashboard/sessions",
            "/api/v1/chat/history/sessions;a=%2Fwebhook", "/api/auth/../tenants", "/api/auth/%2e%2e/tenants", "/api/auth/..;/tenants"})
    void rotaPrivadaExigeLogin(String path) {
        assertThat(call(path, null)).isNull();
        assertThat(status).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(call(path, "token-invalido")).isNull();
    }

    @Test
    void aEmpresaVemSempreDoToken() {
        HttpHeaders headers = call("/api/v1/chat/history/sessions", token("t1"));
        assertThat(headers.get("X-Tenant-Id")).containsExactly("t1");
        assertThat(headers.get("X-User-Id")).containsExactly("u1");
        assertThat(call("/api/v1/chat/history/sessions", token("")).containsKey("X-Tenant-Id")).isFalse();
    }
}
