package com.amulya.loaneligibilitysystem.dto.response;

import java.math.BigDecimal;

public record CustomerProfileResponse(Long id, String fullName, Integer age,
                                      BigDecimal monthlyIncome, String employmentType, BigDecimal existingEmi) {}