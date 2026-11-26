package com.amulya.loaneligibilitysystem.dto.response;

import com.amulya.loaneligibilitysystem.entity.Role;

public record RegisterResponse(Long id, String username, String email, Role role) {}