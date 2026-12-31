package com.rival.user_service_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePasswordRequestDTO(
        @NotBlank(message = "Informe a sua senha atual.")
        String currentPassword,

        @NotBlank(message = "Informe a nova senha.")
        @Size(min = 6, message = "A senha deve ter pelo menos 6 caracteres.")
        String newPassword
) {}