package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.response.EligibilityResponse;
import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.repository.LoanApplicationRepository;
import com.amulya.loaneligibilitysystem.repository.LoanProductRepository;
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.entity.LoanApplication;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;


import java.math.BigDecimal;
import java.util.List;
import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@ExtendWith(MockitoExtension.class)
class EligibilityServiceTest {

    @Mock private CreditScoreService creditScoreService;
    @Mock private CustomerProfileService customerProfileService;
    @Mock private LoanProductRepository loanProductRepository;
    @Mock private LoanApplicationRepository applicationRepository;

    @InjectMocks private EligibilityService service;
    private CustomerProfile customer;
    private LoanProduct product;

    @BeforeEach
    void setUp() {
        customer = new CustomerProfile();
        customer.setId(1L);
        customer.setMonthlyIncome(new BigDecimal("100000"));//INCOME
        customer.setExistingEmi(new BigDecimal("0"));// EXISTING EMI
        customer.setAge(30);

        product = new LoanProduct();
        product.setMinAmount(new BigDecimal("10000"));
        product.setMaxAmount(new BigDecimal("500000"));
        product.setMinTenureMonths(6);
        product.setMaxTenureMonths(60);
        product.setMinCreditScore(650);
        product.setInterestRate(BigDecimal.ZERO);
    }

    private void scoreIs(int score) {
        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
                .thenReturn(score);
    }

    @Test
    void goodCustomerIsEligible() {
//        // 1. Teach the fake credit-score service what to answer
//        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
//                .thenReturn(700);
        scoreIs(700);

//        // 2. Create a customer by hand
//        CustomerProfile customer = new CustomerProfile();
//        customer.setId(1L);
//        customer.setMonthlyIncome(new BigDecimal("100000"));
//        customer.setExistingEmi(new BigDecimal("0"));
//        customer.setAge(30);
//
//        // 3. Create a loan product by hand
//        LoanProduct product = new LoanProduct();
//        product.setMinAmount(new BigDecimal("10000"));
//        product.setMaxAmount(new BigDecimal("500000"));
//        product.setMinTenureMonths(6);
//        product.setMaxTenureMonths(60);
//        product.setMinCreditScore(650);
//        product.setInterestRate(BigDecimal.ZERO);

        // 4. Call the real method
        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        // 5. Check the answer
        assertTrue(result.eligible());
        assertTrue(result.reasons().isEmpty());
    }
    @Test
    void lowCreditScoreIsRejected() {
// CHANGED: the fake score service now answers 600
//        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
//                .thenReturn(600);
        scoreIs(600);
        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);//NEW EMI

        // CHANGED: now we expect a rejection
        assertFalse(result.eligible());
        assertEquals(1, result.reasons().size());
        System.out.println(result.reasons());

        assertTrue(result.reasons().contains("Credit score 600 is below the required 650"));
//        assertEquals(List.of("Credit score 601 is below the required 650"), result.reasons());
    }
    @Test
    void amountBelowMinimumIsRejected() {
//        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
//                .thenReturn(700);

        scoreIs(700);

        // CHANGED: amount is 5000, below the product minimum of 10000
        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("5000"), 12);

        assertFalse(result.eligible());
        assertEquals(1, result.reasons().size());
        assertTrue(result.reasons().contains("Amount must be between 10000 and 500000"));
    }
    @Test
    void amountAboveMaximumIsRejected() {
//        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
//                .thenReturn(700);

        scoreIs(700);

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("500001"), 12);

        assertFalse(result.eligible());
        assertEquals(1, result.reasons().size());
        assertTrue(result.reasons().contains("Amount must be between 10000 and 500000"));
    }
    @Test
    void tenureBelowMinimumIsRejected() {
//        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
//                .thenReturn(700);

        scoreIs(700);

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 3);

        assertFalse(result.eligible());
        assertEquals(1, result.reasons().size());
        System.out.println(result.reasons());
        assertTrue(result.reasons().contains("Tenure must be between 6 and 60 months"));
    }
    @Test
    void tenureAboveMaximumIsRejected() {
//        when(creditScoreService.calculate(any(CustomerProfile.class), any(BigDecimal.class)))
//                .thenReturn(700);

        scoreIs(700);

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("300000"), 61);

        assertFalse(result.eligible());
        assertEquals(1, result.reasons().size());
        System.out.println(result.reasons());
        assertTrue(result.reasons().contains("Tenure must be between 6 and 60 months"));
    }
    @Test
    void approvedLoansCountAndNewEmiTowardsEmiLimit() {
        scoreIs(700);

        // 1. An OLD loan that is already approved (amount 540000 → its EMI is 45000)//COMMITTED EMI
        LoanApplication approvedLoan = new LoanApplication();
        approvedLoan.setRequestedAmount(new BigDecimal("540000"));
        approvedLoan.setTenureMonths(12);
        approvedLoan.setProduct(product);        // 0% interest → EMI = 540000 / 12

        // 2. The fake repository returns that old loan as "approved"
        when(applicationRepository.findByCustomerIdAndStatus(1L, ApplicationStatus.APPROVED))
                .thenReturn(List.of(approvedLoan));

        // 3. The NEW application: 120000 over 12 months → new EMI is 10000
        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        // 4. Check: committed 45000 + new 10000 = 55000, above the 50000 limit → rejected
        assertFalse(result.eligible());//AssertFalse expects NotEligible then only the test passes
        assertEquals(1, result.reasons().size());
        assertTrue(result.reasons().contains("Total EMIs would exceed 50% of monthly income"));
        assertEquals(0, new BigDecimal("45000").compareTo(result.committedEmi()));   // committed only, not 55000
    }
    @Test
    void committedEmiAddsExistingEmiAndAllApprovedLoans() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("10000"));      // the ONE change to the baseline

        LoanApplication loan1 = new LoanApplication();
        loan1.setRequestedAmount(new BigDecimal("60000"));
        loan1.setTenureMonths(12);
        loan1.setProduct(product);                             // EMI = 60000 / 12 = 5000

        LoanApplication loan2 = new LoanApplication();
        loan2.setRequestedAmount(new BigDecimal("36000"));
        loan2.setTenureMonths(12);
        loan2.setProduct(product);                             // EMI = 36000 / 12 = 3000

        when(applicationRepository.findByCustomerIdAndStatus(1L, ApplicationStatus.APPROVED))
                .thenReturn(List.of(loan1, loan2));

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);// current requesting amount

        assertEquals(0, new BigDecimal("18000").compareTo(result.committedEmi()));
        assertTrue(result.eligible());// eligible bcz it only considers commited emi(existing + approved loans EMI) +new emi < emi limit
    }
//    @Test
//    void committedEmiAddsExistingEmiandAllApprovedLoans() {
//        scoreIs(700);
//        customer.setExistingEmi(new BigDecimal("10000"));      // the ONE change to the baseline
//
//        LoanApplication loan1 = new LoanApplication();
//        loan1.setRequestedAmount(new BigDecimal("60000"));
//        loan1.setTenureMonths(12);
//        loan1.setProduct(product);                             // EMI = 60000 / 12 = 5000
//
//        LoanApplication loan2 = new LoanApplication();
//        loan2.setRequestedAmount(new BigDecimal("72000"));
//        loan2.setTenureMonths(12);
//        loan2.setProduct(product);                             // EMI = 72000 / 12 = 6000
//
//        when(applicationRepository.findByCustomerIdAndStatus(1L, ApplicationStatus.APPROVED))
//                .thenReturn(List.of(loan1, loan2));// 10k+5k+6k=21k
//
//        EligibilityResponse result =
//                service.evaluate(customer, product, new BigDecimal("120000"), 12);// current requesting amount.21k+10k=31k <50k still eligible
//        System.out.println(result.committedEmi());
//        assertEquals(0, new BigDecimal("18000").compareTo(result.committedEmi()));//committed emi 18k
//        assertTrue(result.eligible());
//    }
//expected: <0> but was: <-1>
//Comparison Failure:
//Expected :0
//Actual   :-1 (as it is expecting 18k)The test's last assert checks only the committed part, so the code produces 21000 but the test expects 18000, and that mismatch is what fails.
@Test
void committedEmiIsPassedToCreditScoreService() {//. It checks one thing: does the officer give the score service the right EMI?
    scoreIs(700);
    customer.setExistingEmi(new BigDecimal("10000"));
    LoanApplication loan = new LoanApplication();
    loan.setRequestedAmount(new BigDecimal("60000"));
    loan.setTenureMonths(12);
    loan.setProduct(product);                          // EMI = 60000 / 12 = 5000

    when(applicationRepository.findByCustomerIdAndStatus(1L, ApplicationStatus.APPROVED))
            .thenReturn(List.of(loan));

    service.evaluate(customer, product, new BigDecimal("120000"), 12);

    ArgumentCaptor<BigDecimal> captor = ArgumentCaptor.forClass(BigDecimal.class);
    verify(creditScoreService).calculate(eq(customer), captor.capture());

 assertEquals(0, new BigDecimal("15000").compareTo(captor.getValue()));// committed emi
    //The committed EMI goes to the score service to calculate the score, not "for the loan application".
//// checks the officer hands the score service the committed EMI (15000), not the stale existingEmi (10000)

}
    @Test
    void affordableAmountIsRoomLeftTimesMonths() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("40000"));     // the ONE change to the baseline

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertEquals(0, new BigDecimal("120000").compareTo(result. maxAffordableAmount()),
                "affordable was " + result. maxAffordableAmount());
        assertEquals(0, new BigDecimal("120000").compareTo(result.maxEligibleAmount()),
                "maxEligible was " + result.maxEligibleAmount());
    }
    @Test
    void loanRunningPastMaxAgeIsRejected() {
        scoreIs(700);
        customer.setAge(70);                                  // the ONE change

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertFalse(result.eligible());
        assertEquals(1, result.reasons().size());
        assertTrue(result.reasons().contains("Loan would run past age 65"));
    }
    @Test
    void affordableAmountBelowProductMinimumGivesZeroMaxEligible() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("49500"));     // the ONE change

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertEquals(0, new BigDecimal("6000").compareTo(result.maxAffordableAmount()),
                "affordable was " + result.maxAffordableAmount());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.maxEligibleAmount()),
                "maxEligible was " + result.maxEligibleAmount());
    }
    @Test
    void checkThrowsWhenProductNotFound() {
        when(customerProfileService.getEntity("amulya")).thenReturn(customer);
        when(loanProductRepository.findById(99L)).thenReturn(Optional.empty());

        LoanApplyRequest request = new LoanApplyRequest(99L, new BigDecimal("120000"), 12);

        assertThrows(ResourceNotFoundException.class,
                () -> service.check("amulya", request));
    }
    @Test
    void checkLoadsProfileAndProductThenEvaluates() {
        scoreIs(700);
        when(customerProfileService.getEntity("amulya")).thenReturn(customer);
        when(loanProductRepository.findById(1L)).thenReturn(Optional.of(product));

        LoanApplyRequest request = new LoanApplyRequest(1L, new BigDecimal("120000"), 12);

        EligibilityResponse result = service.check("amulya", request);

        assertTrue(result.eligible());
        verify(loanProductRepository).findById(1L);
    }
    @Test
    void totalEmiExactlyAtLimitIsAccepted() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("40000"));     // the ONE change

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertTrue(result.eligible());
        assertTrue(result.reasons().isEmpty());
    }

    @Test
    void totalEmiJustOverLimitIsRejected() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("40000.01"));  // one paisa more

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertFalse(result.eligible());
        assertTrue(result.reasons().contains("Total EMIs would exceed 50% of monthly income"));
    }
    @Test
    void affordableAmountIsCappedAtProductMaximum() {
        scoreIs(700);

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertEquals(0, new BigDecimal("500000").compareTo(result.maxAffordableAmount()),
                "affordable was " + result.maxAffordableAmount());
        assertEquals(0, new BigDecimal("500000").compareTo(result.maxEligibleAmount()),
                "maxEligible was " + result.maxEligibleAmount());
    }

    @Test
    void customerAlreadyOverLimitGetsZeroAffordable() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("60000"));     // above the 50000 limit already

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        assertEquals(0, BigDecimal.ZERO.compareTo(result.maxAffordableAmount()),
                "affordable was " + result.maxAffordableAmount());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.maxEligibleAmount()),
                "maxEligible was " + result.maxEligibleAmount());
    }
    @Test
    void calculateEmiWithInterest() {
        BigDecimal emi = service.calculateEmi(new BigDecimal("100000"), new BigDecimal("12"), 12);

        assertEquals(new BigDecimal("8884.88"), emi);
    }

    @Test
    void calculateEmiWithZeroInterestDividesEvenly() {
        BigDecimal emi = service.calculateEmi(new BigDecimal("12000"), BigDecimal.ZERO, 12);

        assertEquals(new BigDecimal("1000.00"), emi);
    }
    @Test
    void affordableAmountWithInterestIsLessThanWithoutInterest() {
        scoreIs(700);
        customer.setExistingEmi(new BigDecimal("40000"));     // room left = 10000 a month
        product.setInterestRate(new BigDecimal("12"));        // the ONE change: 12% a year

        EligibilityResponse result =
                service.evaluate(customer, product, new BigDecimal("120000"), 12);

        // At 0% interest this room would allow 10000 × 12 = 120000.
        // At 12% it allows about 112551, so it must be below 120000 but above 100000.
        assertTrue(result.maxAffordableAmount().compareTo(new BigDecimal("120000")) < 0,
                "affordable was " + result.maxAffordableAmount());
        assertTrue(result.maxAffordableAmount().compareTo(new BigDecimal("100000")) > 0,
                "affordable was " + result.maxAffordableAmount());
    }
}