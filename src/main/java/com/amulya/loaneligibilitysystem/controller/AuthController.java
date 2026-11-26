package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.LoginRequest;
import com.amulya.loaneligibilitysystem.dto.request.RegisterRequest;
import com.amulya.loaneligibilitysystem.dto.request.RefreshRequest;

import com.amulya.loaneligibilitysystem.dto.response.AuthResponse;
import com.amulya.loaneligibilitysystem.dto.response.RegisterResponse;
import com.amulya.loaneligibilitysystem.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {


        return authService.login(request);
    }
        @PostMapping("/refresh")
        public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
            return authService.refresh(request);
        }

        @PostMapping("/logout")
        public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
            authService.logout(request.refreshToken());
            return ResponseEntity.noContent().build();
        }
    }
