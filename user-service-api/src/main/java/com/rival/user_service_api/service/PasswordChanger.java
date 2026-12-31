package com.rival.user_service_api.service;

import com.rival.user_service_api.entity.PasswordHistoryEntity;
import com.rival.user_service_api.entity.UserEntity;
import com.rival.user_service_api.exception.InvalidRequestException;
import com.rival.user_service_api.repository.PasswordHistoryRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Único lugar que troca a senha de uma conta existente. Chamar dentro de uma transação e só depois
 * de confirmar que é o dono: as recusas revelam senhas que ele já usou.
 */
@Component
public class PasswordChanger {

    /** Cada comparação com BCrypt é lenta de propósito, por isso o histórico tem limite */
    static final int REMEMBERED_PASSWORDS = 10;
    private static final int BCRYPT_MAX_BYTES = 72;

    private final PasswordHistoryRepository history;
    private final PasswordEncoder passwordEncoder;

    public PasswordChanger(PasswordHistoryRepository history, PasswordEncoder passwordEncoder) {
        this.history = history;
        this.passwordEncoder = passwordEncoder;
    }

    public void change(UserEntity user, String newPassword) {
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new InvalidRequestException("A senha é longa demais.");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new InvalidRequestException("A nova senha precisa ser diferente da atual.");
        }
        List<PasswordHistoryEntity> previous = history.findByUserIdOrderByReplacedAtDesc(user.getId());
        if (previous.stream().anyMatch(old -> passwordEncoder.matches(newPassword, old.getPasswordHash()))) {
            throw new InvalidRequestException("Você já usou esta senha antes. Escolha uma nova.");
        }

        history.save(new PasswordHistoryEntity(user.getId(), user.getPassword()));
        if (previous.size() >= REMEMBERED_PASSWORDS) {
            history.deleteAll(previous.subList(REMEMBERED_PASSWORDS - 1, previous.size()));
        }
        user.setPassword(passwordEncoder.encode(newPassword));
    }
}
