package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class CreditScoreService {

    public int calculate(CustomerProfile p) {
        return calculate(p, p.getExistingEmi());
    }

    public int calculate(CustomerProfile p, BigDecimal totalEmi) {
        int score = 600;

        BigDecimal income = p.getMonthlyIncome();
        BigDecimal debtRatio = totalEmi.divide(income, 4, RoundingMode.HALF_UP);

        if (debtRatio.compareTo(new BigDecimal("0.20")) < 0) {
            score += 100;
        } else if (debtRatio.compareTo(new BigDecimal("0.40")) < 0) {
            score += 50;
        } else if (debtRatio.compareTo(new BigDecimal("0.50")) > 0) {
            score -= 75;
        }

        if (income.compareTo(new BigDecimal("100000")) >= 0) {
            score += 60;
        } else if (income.compareTo(new BigDecimal("50000")) >= 0) {
            score += 40;
        } else if (income.compareTo(new BigDecimal("25000")) >= 0) {
            score += 20;
        }

        if ("SALARIED".equals(p.getEmploymentType())) {
            score += 30;
        }
        if (p.getAge() >= 25 && p.getAge() <= 55) {
            score += 20;
        }

        return Math.max(300, Math.min(900, score));
    }
}