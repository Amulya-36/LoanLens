package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.LoginRequest;
import com.amulya.loaneligibilitysystem.dto.request.RefreshRequest;
import com.amulya.loaneligibilitysystem.dto.request.RegisterRequest;
import com.amulya.loaneligibilitysystem.dto.response.AuthResponse;
import com.amulya.loaneligibilitysystem.dto.response.RegisterResponse;
import com.amulya.loaneligibilitysystem.entity.RefreshToken;
import com.amulya.loaneligibilitysystem.entity.Role;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import com.amulya.loaneligibilitysystem.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new BadRequestException("Username already taken");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new BadRequestException("Email already registered");
        }

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(Role.CUSTOMER);

        User saved = userRepository.save(user);
        return new RegisterResponse(saved.getId(), saved.getUsername(),
                saved.getEmail(), saved.getRole());
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BadCredentialsException("Invalid username or password");
        }


        String accessToken = jwtUtil.generateToken(user.getUsername(), user.getRole());
        RefreshToken refresh = refreshTokenService.create(user);
        return new AuthResponse(accessToken, refresh.getToken(), "Bearer",
                user.getUsername(), user.getRole());

    }
    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        RefreshToken old = refreshTokenService.verify(request.refreshToken());
        User user = old.getUser();

        String accessToken = jwtUtil.generateToken(user.getUsername(), user.getRole());
        RefreshToken fresh = refreshTokenService.create(user);   // rotation: the old one is deleted
        return new AuthResponse(accessToken, fresh.getToken(), "Bearer",
                user.getUsername(), user.getRole());
    }

    public void logout(String refreshToken) {
        refreshTokenService.delete(refreshToken);
    }
}