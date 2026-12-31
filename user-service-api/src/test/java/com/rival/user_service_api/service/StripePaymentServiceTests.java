package com.rival.user_service_api.service;

import com.rival.user_service_api.dto.payment.CreateCheckoutRequestDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Confere os parâmetros enviados à Stripe, sem fazer chamadas à API. */
class StripePaymentServiceTests {

    private final UUID tenantId = UUID.randomUUID();
    private final StripePaymentService service = new StripePaymentService(null);

    @BeforeEach
    void configure() {
        ReflectionTestUtils.setField(service, "successUrl", "http://app/ok");
        ReflectionTestUtils.setField(service, "cancelUrl", "http://app/cancel");
        ReflectionTestUtils.setField(service, "returnUrl", "http://app/return");
    }

    private Map<String, Object> params(boolean embedded) {
        return params(embedded, "en");
    }

    private Map<String, Object> params(boolean embedded, String locale) {
        return service.buildSessionParams(new CreateCheckoutRequestDTO(tenantId, "price_1", embedded, locale), "cus_1").toMap();
    }

    @ParameterizedTest
    @CsvSource({"pt, pt-BR", "en, en", "es, es", "fr, auto", ", auto"})
    void abreNoIdiomaDoPainel(String locale, String expected) {
        assertThat(params(true, locale)).containsEntry("locale", expected);
    }

    @Test
    void checkoutIncorporadoSoUsaReturnUrl() {
        assertThat(params(true))
                .containsEntry("ui_mode", "embedded")
                .containsEntry("redirect_on_completion", "if_required")
                .containsEntry("return_url", "http://app/return")
                .containsEntry("mode", "subscription")
                .containsEntry("locale", "en")
                .containsEntry("metadata", Map.of("tenantId", tenantId.toString()))
                .doesNotContainKeys("success_url", "cancel_url"); // a Stripe recusa os três juntos
    }

    @Test
    void checkoutHospedadoContinuaIgual() {
        assertThat(params(false))
                .containsEntry("success_url", "http://app/ok")
                .containsEntry("cancel_url", "http://app/cancel")
                .doesNotContainKeys("ui_mode", "return_url", "redirect_on_completion");
    }
}
