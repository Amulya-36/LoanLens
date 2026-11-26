package com.amulya.loaneligibilitysystem.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record EligibilityResponse(boolean eligible, int creditScore, BigDecimal emi,
                                  BigDecimal maxAffordableAmount, BigDecimal maxEligibleAmount,
                                  BigDecimal committedEmi, List<String> reasons) {}