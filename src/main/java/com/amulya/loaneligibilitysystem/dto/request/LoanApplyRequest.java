package com.amulya.loaneligibilitysystem.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record LoanApplyRequest(
        @NotNull Long productId,
        @NotNull @Positive BigDecimal amount,
        @NotNull @Positive Integer tenureMonths
) {}