package com.rival.user_service_api.dto.payment;

public record CheckoutResponseDTO(
        String checkoutUrl,  // página hospedada pela Stripe
        String clientSecret  // formulário incorporado no painel
) {}