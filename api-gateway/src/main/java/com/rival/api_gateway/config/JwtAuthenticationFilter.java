package com.rival.api_gateway.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Component
public class JwtAuthenticationFilter implements GlobalFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final String TENANT_HEADER = "X-Tenant-Id";
    private static final String USER_HEADER = "X-User-Id";

    /**
     * Rotas sem login. O caminho inteiro tem de coincidir: procurar só um trecho liberaria
     * rotas parecidas, como /chat/send-agent por causa de /chat/send.
     */
    private static final Pattern PUBLIC_PATHS = Pattern.compile(
            "/api/(v1/)?auth/.*"
                    + "|/api/v1/chat/send(-flow)?"
                    // Só o histórico de uma conversa (widget); a lista /history/sessions exige login
                    + "|/api/v1/chat/history/[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"
                    + "|/api/v1/files/upload"
                    + "|/api/v1/nlp/training/fetch-json"
                    + "|/api/v1/(whatsapp|meta)/webhook(/.*)?"
                    + "|/api/payments/webhook"
                    + "|/widget(/.*)?"
                    + "|/ws-chat(/.*)?");

    @Value("${jwt.secret:ChaveSecretaSuperSeguraComMaisDe32CaracteresRivalChat2026!}")
    private String secret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 1. Libera solicitações OPTIONS (Preflight CORS)
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }

        // 2. Libera rotas públicas e do Chat embarcado/Widget
        if (isPublic(path)) {
            // Sem login validado, a empresa informada pelo cliente não é confiável
            ServerHttpRequest anonymous = request.mutate().headers(headers -> {
                headers.remove(TENANT_HEADER);
                headers.remove(USER_HEADER);
            }).build();
            return chain.filter(exchange.mutate().request(anonymous).build());
        }

        // 3. Valida cabeçalho Authorization para rotas privadas
        if (!request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
            log.warn("Gateway Bloqueou: Cabeçalho Authorization ausente na rota {}", path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("Gateway Bloqueou: Formato de token inválido na rota {}", path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7).replace("\"", "").trim();

        try {
            SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String tenantId = claims.get("tenantId", String.class);
            String userId = claims.get("userId", String.class);

            // Fallback: si el JWT guarda el UUID en 'id' o 'sub'
            if (tenantId == null || tenantId.isBlank()) {
                tenantId = claims.get("id", String.class);
            }
            if (tenantId == null || tenantId.isBlank()) {
                String sub = claims.getSubject();
                if (sub != null && sub.matches("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")) {
                    tenantId = sub;
                }
            }

            final String finalTenantId = tenantId;
            final String finalUserId = userId;

            ServerHttpRequest mutatedRequest = request.mutate()
                    .headers(httpHeaders -> {
                        // Só vale a empresa do token, nunca a enviada pelo cliente
                        httpHeaders.remove(TENANT_HEADER);
                        httpHeaders.remove(USER_HEADER);
                        if (finalTenantId != null && !finalTenantId.isBlank()) {
                            httpHeaders.set(TENANT_HEADER, finalTenantId);
                        }
                        if (finalUserId != null && !finalUserId.isBlank()) {
                            httpHeaders.set(USER_HEADER, finalUserId);
                        }
                    })
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (Exception e) {
            log.error("Erro na validação do JWT no Gateway na rota {}: {}", path, e.getMessage());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }

    /** Recusa também ".." e ";", que o serviço de destino interpretaria como outro caminho. */
    private static boolean isPublic(String path) {
        return !path.contains("..") && !path.contains(";") && PUBLIC_PATHS.matcher(path).matches();
    }
}
