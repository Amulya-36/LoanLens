package com.amulya.loaneligibilitysystem.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record LoanProductRequest(
        @NotBlank String name,
        @NotNull @Positive @DecimalMax("100.00") BigDecimal interestRate,
        @NotNull @Positive BigDecimal minAmount,
        @NotNull @Positive BigDecimal maxAmount,
        @NotNull @Min(1) Integer minTenureMonths,
        @NotNull @Min(1) Integer maxTenureMonths,
        @NotNull @Min(300) @Max(900) Integer minCreditScore
) {}