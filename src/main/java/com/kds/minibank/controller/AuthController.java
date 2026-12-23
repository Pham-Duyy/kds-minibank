package com.kds.minibank.controller;

import com.kds.minibank.dto.ChangePasswordRequest;
import com.kds.minibank.dto.ChangePasswordResponse;
import com.kds.minibank.dto.LoginRequest;
import com.kds.minibank.dto.LoginResponse;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.service.AuthService;
import com.kds.minibank.service.PasswordService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;
    private final PasswordService passwordService;

    public AuthController(AuthService authService, PasswordService passwordService) {
        this.authService = authService;
        this.passwordService = passwordService;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/auth/change-password")
    public ChangePasswordResponse changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return passwordService.change(request);
    }

    @PostMapping("/customers/{id}/reset-password")
    public ResetPasswordResponse resetPassword(@PathVariable long id) {
        return passwordService.reset(id);
    }
}
