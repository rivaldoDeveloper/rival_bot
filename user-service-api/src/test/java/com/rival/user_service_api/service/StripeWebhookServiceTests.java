package com.rival.user_service_api.service;

import com.rival.user_service_api.entity.TenantEntity;
import com.rival.user_service_api.enums.SubscriptionStatus;
import com.rival.user_service_api.repository.TenantRepository;
import com.stripe.net.Webhook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Eventos assinados como os da Stripe, sem chamar a API nem o banco. */
class StripeWebhookServiceTests {

    private static final String SECRET = "segredo-de-teste";
    private static final String NEWER_API = "2025-09-30.clover";

    private final UUID tenantId = UUID.randomUUID();
    private final TenantEntity tenant = new TenantEntity();
    private final TenantRepository repository = mock(TenantRepository.class);
    private final StripeWebhookService service = new StripeWebhookService(repository);

    @BeforeEach
    void setUp() {
        tenant.setStripeCustomerId("cus_1");
        when(repository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(repository.findAll()).thenReturn(List.of(tenant));
    }

    private void receive(String apiVersion, String type, String object) throws Exception {
        String payload = """
                {"id":"evt_1","object":"event","api_version":"%s","type":"%s","data":{"object":%s}}"""
                .formatted(apiVersion, type, object);
        long now = System.currentTimeMillis() / 1000;
        String signature = Webhook.Util.computeHmacSha256(SECRET, now + "." + payload);
        service.processStripeEvent(Webhook.constructEvent(payload, "t=" + now + ",v1=" + signature, SECRET));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2023-10-16", NEWER_API})
    void ativaOPlanoComQualquerVersaoDaApi(String apiVersion) throws Exception {
        receive(apiVersion, "checkout.session.completed", """
                {"id":"cs_1","object":"checkout.session","subscription":"sub_1","metadata":{"tenantId":"%s"}}""".formatted(tenantId));
        assertThat(tenant.getSubscriptionStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(tenant.getStripeSubscriptionId()).isEqualTo("sub_1");
        assertThat(tenant.getDueDate()).isAfter(LocalDate.now());
    }

    @ParameterizedTest
    @CsvSource({
            "invoice.paid, invoice, ACTIVE",
            "invoice.payment_failed, invoice, OVERDUE",
            "customer.subscription.deleted, subscription, CANCELED"
    })
    void acompanhaAAssinatura(String type, String object, SubscriptionStatus expected) throws Exception {
        receive(NEWER_API, type, "{\"id\":\"x_1\",\"object\":\"%s\",\"customer\":\"cus_1\"}".formatted(object));
        assertThat(tenant.getSubscriptionStatus()).isEqualTo(expected);
    }

    @Test
    void ignoraEventosQueNaoUsa() throws Exception {
        SubscriptionStatus before = tenant.getSubscriptionStatus();
        receive(NEWER_API, "customer.created", "{\"id\":\"cus_1\",\"object\":\"customer\"}");
        assertThat(tenant.getSubscriptionStatus()).isEqualTo(before);
    }
}
