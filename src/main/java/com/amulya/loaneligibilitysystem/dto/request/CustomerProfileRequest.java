package com.amulya.loaneligibilitysystem.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CustomerProfileRequest(
        @NotBlank String fullName,
        @NotNull @Min(18) @Max(80) Integer age,
        @NotNull @Positive BigDecimal monthlyIncome,
        @NotBlank @Pattern(regexp = "SALARIED|SELF_EMPLOYED",
                message = "must be SALARIED or SELF_EMPLOYED") String employmentType,
        @NotNull @PositiveOrZero BigDecimal existingEmi
) {}