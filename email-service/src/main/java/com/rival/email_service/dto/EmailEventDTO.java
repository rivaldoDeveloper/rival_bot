package com.rival.email_service.dto;

import com.rival.email_service.enums.EmailEventType;

public record EmailEventDTO(
        EmailEventType type,
        String to,
        String userName,
        String payload // Link de confirmação OU Código de 6 dígitos
) {}