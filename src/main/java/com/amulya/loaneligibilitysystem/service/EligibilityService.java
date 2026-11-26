package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.dto.response.EligibilityResponse;
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;          // NEW
import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.LoanApplicationRepository;  // NEW
import com.amulya.loaneligibilitysystem.repository.LoanProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;           // NEW

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.*;
import java.util.Optional;
import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import java.util.Optional;


@Service
@RequiredArgsConstructor
public class EligibilityService {

    private static final BigDecimal MAX_EMI_RATIO = new BigDecimal("0.50");
    private static final int MAX_AGE_AT_MATURITY = 65;
    private static final MathContext MC = new MathContext(20);

    private final CreditScoreService creditScoreService;
    private final CustomerProfileService customerProfileService;
    private final LoanProductRepository loanProductRepository;
    private final LoanApplicationRepository applicationRepository;         // NEW

    @Transactional(readOnly = true)                                        // NEW
    public EligibilityResponse check(String username, LoanApplyRequest request) {
        CustomerProfile profile = customerProfileService.getEntity(username);
        LoanProduct product = loanProductRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan product not found: " + request.productId()));
        return evaluate(profile, product, request.amount(), request.tenureMonths());
    }

    public EligibilityResponse evaluate(CustomerProfile profile, LoanProduct product,
                                        BigDecimal amount, int tenureMonths) {
        List<String> reasons = new ArrayList<>();

        BigDecimal committedEmi = committedEmi(profile);                   // NEW
        int score = creditScoreService.calculate(profile, committedEmi);   // CHANGED

        if (amount.compareTo(product.getMinAmount()) < 0
                || amount.compareTo(product.getMaxAmount()) > 0) {
            reasons.add("Amount must be between " + product.getMinAmount()
                    + " and " + product.getMaxAmount());
        }
        if (tenureMonths < product.getMinTenureMonths()
                || tenureMonths > product.getMaxTenureMonths()) {
            reasons.add("Tenure must be between " + product.getMinTenureMonths()
                    + " and " + product.getMaxTenureMonths() + " months");
        }
        if (score < product.getMinCreditScore()) {
            reasons.add("Credit score " + score + " is below the required "
                    + product.getMinCreditScore());
        }
        if (profile.getAge() + tenureMonths / 12 > MAX_AGE_AT_MATURITY) {
            reasons.add("Loan would run past age " + MAX_AGE_AT_MATURITY);
        }

        BigDecimal emi = calculateEmi(amount, product.getInterestRate(), tenureMonths);
        BigDecimal emiLimit = profile.getMonthlyIncome().multiply(MAX_EMI_RATIO);
        if (committedEmi.add(emi).compareTo(emiLimit) > 0) {               // CHANGED
            reasons.add("Total EMIs would exceed 50% of monthly income");
        }

//        BigDecimal maxAmount = maxAffordableAmount(profile, committedEmi, product, tenureMonths); // CHANGED
//        return new EligibilityResponse(reasons.isEmpty(), score, emi, maxAmount, committedEmi,reasons);
        BigDecimal affordable = maxAffordableAmount(profile, committedEmi, product, tenureMonths);
        BigDecimal maxEligible = affordable.compareTo(product.getMinAmount()) < 0
                ? BigDecimal.ZERO.setScale(2)
                : affordable;

        return new EligibilityResponse(reasons.isEmpty(), score, emi,
                affordable, maxEligible, committedEmi, reasons);
    }

    // NEW: declared EMI + EMIs of all APPROVED applications
    private BigDecimal committedEmi(CustomerProfile profile) {
        BigDecimal approvedEmi = applicationRepository
                .findByCustomerIdAndStatus(profile.getId(), ApplicationStatus.APPROVED)
                .stream()
                .map(a -> calculateEmi(a.getRequestedAmount(),
                        a.getProduct().getInterestRate(), a.getTenureMonths()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return profile.getExistingEmi().add(approvedEmi);
    }

    // EMI = P * r * (1+r)^n / ((1+r)^n - 1), where r is the monthly rate
    public BigDecimal calculateEmi(BigDecimal principal, BigDecimal annualRate, int months) {
        BigDecimal r = monthlyRate(annualRate);
        if (r.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        }
        BigDecimal pow = BigDecimal.ONE.add(r).pow(months, MC);
        return principal.multiply(r).multiply(pow)
                .divide(pow.subtract(BigDecimal.ONE), MC)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // CHANGED: takes committedEmi instead of reading profile.getExistingEmi()
    private BigDecimal maxAffordableAmount(CustomerProfile profile, BigDecimal committedEmi,
                                           LoanProduct product, int months) {
        BigDecimal affordableEmi = profile.getMonthlyIncome().multiply(MAX_EMI_RATIO)
                .subtract(committedEmi);
        if (affordableEmi.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal r = monthlyRate(product.getInterestRate());
        BigDecimal principal;
        if (r.signum() == 0) {
            principal = affordableEmi.multiply(BigDecimal.valueOf(months));
        } else {
            BigDecimal pow = BigDecimal.ONE.add(r).pow(months, MC);
            principal = affordableEmi.multiply(pow.subtract(BigDecimal.ONE))
                    .divide(r.multiply(pow), MC);
        }
//        return principal.min(product.getMaxAmount()).setScale(2, RoundingMode.HALF_UP);

        BigDecimal result = principal.min(product.getMaxAmount()).setScale(2, RoundingMode.HALF_UP);
        return result;
    }

    private BigDecimal monthlyRate(BigDecimal annualRatePercent) {
        return annualRatePercent.divide(BigDecimal.valueOf(1200), MC);
    }
}