package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CreditScoreServiceTest {

    private CreditScoreService service;

    @BeforeEach
    void setUp() {
        service = new CreditScoreService();
//        System.out.println("setUp called");
    }

    // Helper: builds a profile so each test stays short.
    // Adjust the setter names if yours are different.
    private CustomerProfile profile(String income, String existingEmi,
                                    String employmentType, int age) {
        CustomerProfile p = new CustomerProfile();
        p.setMonthlyIncome(new BigDecimal(income));
        p.setExistingEmi(new BigDecimal(existingEmi));
        p.setEmploymentType(employmentType);
        p.setAge(age);
        return p;
    }

    // Neutral profile: income/employment/age add nothing, so only EMI changes the score.
    private CustomerProfile neutralWithEmi(String emi) {
        return profile("10000", emi, "SELF_EMPLOYED", 20);
    }

    // ---------- Whole-score tests ----------

    @Test
    @DisplayName("Best applicant gets every bonus: 600+100+60+30+20 = 810")
    void bestApplicant() {
        CustomerProfile p = profile("100000", "10000", "SALARIED", 30);

        assertEquals(810, service.calculate(p));
    }

    @Test
    @DisplayName("Worst applicant: only the debt penalty applies: 600-75 = 525")
    void worstApplicant() {
        CustomerProfile p = profile("20000", "12000", "SELF_EMPLOYED", 22);

        assertEquals(525, service.calculate(p));
    }

    // ---------- Debt ratio tiers ----------

    @Test
    @DisplayName("Ratio 0.10 (below 0.20) gives +100")
    void lowDebtRatioGivesBigBonus() {
        assertEquals(700, service.calculate(neutralWithEmi("1000")));
    }

    @Test
    @DisplayName("Ratio exactly 0.20 is NOT below 0.20, so only +50")
    void debtRatioAtTwentyPercent() {
        assertEquals(650, service.calculate(neutralWithEmi("2000")));
    }

    @Test
    @DisplayName("Ratio exactly 0.40 gets no bonus and no penalty")
    void debtRatioAtFortyPercent() {
        assertEquals(600, service.calculate(neutralWithEmi("4000")));
    }

    @Test
    @DisplayName("Ratio exactly 0.50 is not above 0.50, so no penalty")
    void debtRatioAtFiftyPercent() {
        assertEquals(600, service.calculate(neutralWithEmi("5000")));
    }

    @Test
    @DisplayName("Ratio 0.51 (above 0.50) gives -75")
    void highDebtRatioIsPenalised() {
        assertEquals(525, service.calculate(neutralWithEmi("5100")));
    }

    // ---------- Income tiers (EMI = 0, so debt bonus is always +100 -> base 700) ----------

    @ParameterizedTest(name = "income {0} -> score {1}")
    @CsvSource({
            "100000, 760",   // exactly 100000 -> +60
            "99999,  740",   // just below     -> +40
            "50000,  740",   // exactly 50000  -> +40
            "49999,  720",   // just below     -> +20
            "25000,  720",   // exactly 25000  -> +20
            "24999,  700"    // just below     -> +0
    })
    void incomeTierBoundaries(String income, int expectedScore) {
        CustomerProfile p = profile(income, "0", "SELF_EMPLOYED", 20);

        assertEquals(expectedScore, service.calculate(p));
    }

    // ---------- Employment ----------

    @Test
    @DisplayName("Salaried employees get +30")
    void salariedBonus() {
        CustomerProfile p = profile("10000", "0", "SALARIED", 20);

        assertEquals(730, service.calculate(p));   // 600 + 100 + 30
    }

    @Test
    @DisplayName("Non-salaried employees get no employment bonus")
    void nonSalariedNoBonus() {
        CustomerProfile p = profile("10000", "0", "SELF_EMPLOYED", 20);

        assertEquals(700, service.calculate(p));   // 600 + 100
    }

    // ---------- Age ----------

    @ParameterizedTest(name = "age {0} -> score {1}")
    @CsvSource({
            "24, 700",   // too young  -> +0
            "25, 720",   // lower edge -> +20
            "55, 720",   // upper edge -> +20
            "56, 700"    // too old    -> +0
    })
    void ageBoundaries(int age, int expectedScore) {
        CustomerProfile p = profile("10000", "0", "SELF_EMPLOYED", age);

        assertEquals(expectedScore, service.calculate(p));
    }

    // ---------- The two overloads ----------

    @Test
    @DisplayName("calculate(profile) uses the profile's own existingEmi")
    void singleArgUsesExistingEmi() {
        CustomerProfile p = profile("10000", "1000", "SELF_EMPLOYED", 20);

        assertEquals(service.calculate(p, new BigDecimal("1000")), service.calculate(p));
    }

    @Test
    @DisplayName("calculate(profile, totalEmi) uses the EMI passed in, not the profile's")
    void twoArgUsesPassedEmi() {
        CustomerProfile p = profile("10000", "9000", "SELF_EMPLOYED", 20); // profile EMI is high

        int score = service.calculate(p, BigDecimal.ZERO);                 // but we pass 0

        assertEquals(700, score);
    }

    // ---------- Failure case ----------

    @Test
    @DisplayName("Zero income causes a divide-by-zero")
    void zeroIncomeThrows() {
        CustomerProfile p = profile("0", "1000", "SALARIED", 30);

        assertThrows(ArithmeticException.class, () -> service.calculate(p));
    }
}