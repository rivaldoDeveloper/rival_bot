package com.rival.user_service_api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;

public record ResetPasswordRequestDTO(
        @NotBlank(message = "Informe o e-mail.")
        String email,

        @NotBlank(message = "Informe o código recebido por e-mail.")
        String code,

        @NotNull(message = "Informe a nova senha.")
        @Size(min = 6, message = "A senha deve ter pelo menos 6 caracteres.")
        String newPassword
) {
    /** O BCrypt recusa mais de 72 bytes (acentos ocupam 2) */
    @AssertTrue(message = "A senha é longa demais.")
    public boolean isPasswordWithinBcryptLimit() {
        return newPassword == null || newPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
