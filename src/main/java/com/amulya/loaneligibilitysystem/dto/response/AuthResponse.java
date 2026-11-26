package com.amulya.loaneligibilitysystem.dto.response;

import com.amulya.loaneligibilitysystem.entity.Role;

public record AuthResponse(String accessToken, String refreshToken, String tokenType,
                           String username, Role role) {}