package com.rival.chatbot.util;

import com.rival.chatbot.domain.CustomerDataEntity;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.UUID;

/** Posição na lista de conversas: a data e o ID da última já enviada. */
public record SessionCursor(LocalDateTime updatedAt, UUID id) {

    public static SessionCursor of(CustomerDataEntity customer) {
        return new SessionCursor(customer.getUpdatedAt(), customer.getId());
    }

    public static SessionCursor parse(String value) {
        try {
            String[] parts = value.split("_", 2);
            return new SessionCursor(LocalDateTime.parse(parts[0]), UUID.fromString(parts[1]));
        } catch (DateTimeParseException | IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            throw new IllegalArgumentException("Cursor invalido.");
        }
    }

    @Override
    public String toString() {
        return updatedAt + "_" + id;
    }
}
