package com.rival.user_service_api.service;

import com.rival.user_service_api.entity.PasswordResetEntity;
import com.rival.user_service_api.entity.UserEntity;
import com.rival.user_service_api.repository.PasswordResetRepository;
import com.rival.user_service_api.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Optional;

@Service
public class PasswordResetService {

    /** Código pronto para enviar por e-mail */
    public record CodeIssued(String email, String userName, String code) {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final PasswordEncoder passwordEncoder;
    private final PasswordChanger passwordChanger;
    private final ApplicationEventPublisher events;

    public PasswordResetService(UserRepository users, PasswordResetRepository resets,
                                PasswordEncoder passwordEncoder, PasswordChanger passwordChanger,
                                ApplicationEventPublisher events) {
        this.users = users;
        this.resets = resets;
        this.passwordEncoder = passwordEncoder;
        this.passwordChanger = passwordChanger;
        this.events = events;
    }

    /** Não informa se o e-mail existe: quem pergunta pode não ser o dono da conta. */
    @Transactional
    public void requestCode(String email) {
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        // Antes da busca, para a resposta demorar o mesmo com ou sem conta
        String codeHash = passwordEncoder.encode(code);

        // O bloqueio do utilizador impede que pedidos simultâneos furem os limites
        users.findByEmailForUpdate(email.trim()).ifPresent(user -> {
            PasswordResetEntity reset = resets.findById(user.getId())
                    .orElseGet(() -> new PasswordResetEntity(user.getId()));
            if (!reset.issue(codeHash, Instant.now())) return;
            resets.save(reset);
            events.publishEvent(new CodeIssued(user.getEmail(), user.getName(), code));
        });
    }

    /** Devolve false, sem dizer o motivo, se o código não servir. A tentativa gasta fica gravada. */
    @Transactional
    public boolean resetPassword(String email, String code, String newPassword) {
        Optional<UserEntity> user = users.findByEmailForUpdate(email.trim());
        PasswordResetEntity reset = user.flatMap(found -> resets.findById(found.getId())).orElse(null);

        if (reset == null || !reset.spendAttempt(Instant.now())) return false;
        if (!passwordEncoder.matches(code.trim(), reset.getCodeHash())) return false;

        // Se a senha for recusada, a exceção desfaz a transação: o código continua valendo e a tentativa não conta
        passwordChanger.change(user.get(), newPassword);
        reset.markUsed();
        return true;
    }
}
