package com.rival.user_service_api.controller;

import com.rival.user_service_api.dto.ForgotPasswordRequestDTO;
import com.rival.user_service_api.dto.ResetPasswordRequestDTO;
import com.rival.user_service_api.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Rotas públicas (o gateway libera /api/auth/**). */
@RestController
@RequestMapping("/api/auth/password")
public class PasswordResetController {

    private final PasswordResetService service;

    public PasswordResetController(PasswordResetService service) {
        this.service = service;
    }

    @PostMapping("/forgot")
    public Map<String, String> forgot(@RequestBody @Valid ForgotPasswordRequestDTO request) {
        service.requestCode(request.email());
        return Map.of("message", "Se houver uma conta com este e-mail, enviamos um código.");
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset(@RequestBody @Valid ResetPasswordRequestDTO request) {
        return service.resetPassword(request.email(), request.code(), request.newPassword())
                ? ResponseEntity.ok(Map.of("message", "Senha alterada com sucesso."))
                : ResponseEntity.badRequest().body(Map.of("message", "Código inválido ou vencido. Confira ou peça outro."));
    }
}
