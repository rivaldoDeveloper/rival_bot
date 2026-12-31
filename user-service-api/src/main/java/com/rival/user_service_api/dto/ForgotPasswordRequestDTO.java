package com.rival.user_service_api.dto;

import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordRequestDTO(@NotBlank(message = "Informe o e-mail.") String email) {}
