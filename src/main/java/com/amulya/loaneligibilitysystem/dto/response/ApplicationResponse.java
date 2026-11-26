package com.amulya.loaneligibilitysystem.dto.response;

import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ApplicationResponse(Long id, String customerName, String productName,
                                  BigDecimal requestedAmount, Integer tenureMonths, ApplicationStatus status,
                                  String officerRemarks, LocalDateTime appliedAt, LocalDateTime reviewedAt) {}