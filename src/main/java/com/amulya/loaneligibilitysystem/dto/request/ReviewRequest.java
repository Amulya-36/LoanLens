package com.amulya.loaneligibilitysystem.dto.request;

import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record ReviewRequest(@NotNull ApplicationStatus decision, String remarks) {}