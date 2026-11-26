package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.dto.request.ReviewRequest;
import com.amulya.loaneligibilitysystem.dto.response.ApplicationResponse;
import com.amulya.loaneligibilitysystem.dto.response.EligibilityResponse;
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import com.amulya.loaneligibilitysystem.entity.LoanApplication;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.LoanApplicationRepository;
import com.amulya.loaneligibilitysystem.repository.LoanProductRepository;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanApplicationServiceTest {

    @Mock private LoanApplicationRepository applicationRepository;
    @Mock private LoanProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private CustomerProfileService customerProfileService;
    @Mock private EligibilityService eligibilityService;

    @InjectMocks private LoanApplicationService service;

    private CustomerProfile customer;
    private LoanProduct product;
    private LoanApplyRequest request;

    // ---------- Baseline data and helpers ----------

    @BeforeEach
    void setUp() {
        customer = new CustomerProfile();
        customer.setId(1L);

        product = new LoanProduct();
        product.setId(10L);

        request = new LoanApplyRequest(10L, new BigDecimal("120000"), 12);
    }

    private LoanApplication application(ApplicationStatus status) {
        LoanApplication a = new LoanApplication();
        a.setId(5L);
        a.setCustomer(customer);
        a.setProduct(product);
        a.setRequestedAmount(new BigDecimal("120000"));
        a.setTenureMonths(12);
        a.setStatus(status);
        return a;
    }

    // What the fake EligibilityService answers: "eligible"
    private EligibilityResponse eligible() {
        return new EligibilityResponse(true, 700, new BigDecimal("10000"),
                new BigDecimal("500000"), new BigDecimal("500000"), BigDecimal.ZERO, List.of());
    }

    // What the fake EligibilityService answers: "not eligible, for these reasons"
    private EligibilityResponse notEligible(String... reasons) {
        return new EligibilityResponse(false, 600, new BigDecimal("10000"),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(reasons));
    }

    // The fake repository's save() hands back the same object it received (like the real one)
    private void saveReturnsSameEntity() {
        when(applicationRepository.save(any(LoanApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void customerAndProductAreFound() {
        when(customerProfileService.getEntity("amulya")).thenReturn(customer);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
    }

    private LoanApplication pendingApplicationIsFound() {
        LoanApplication a = application(ApplicationStatus.PENDING);
        when(applicationRepository.findById(5L)).thenReturn(Optional.of(a));
        return a;
    }

    private void reEvaluationReturns(LoanApplication a, EligibilityResponse response) {
        when(eligibilityService.evaluate(a.getCustomer(), a.getProduct(),
                a.getRequestedAmount(), a.getTenureMonths())).thenReturn(response);
    }

    // =====================================================================
    //  apply()
    // =====================================================================

    @Test
    void applyThrowsWhenProductNotFound() {
        when(customerProfileService.getEntity("amulya")).thenReturn(customer);// customer exists but not product with id 10
        when(productRepository.findById(10L)).thenReturn(Optional.empty());
//Customer lookup works, but productRepository.findById(10L) returns Optional.empty().
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.apply("amulya", request));//the service failed with the right error


        assertEquals("Loan product not found: 10", ex.getMessage());//response msg is ex.getMessage()
        verify(applicationRepository, never()).save(any(LoanApplication.class));//save() was never called
        //So the test doesn't pass because the product is missing from the repository.
        // It passes because, when the product is missing, the service stops and throws, and save() is never reached.
        //when(...) -> sets up the situation (product not found).
        //assertThrows -> checks how the service reacted (it threw).
        //verify(..., never()) ->checks what the service did not do (it did not save).
    }

    @Test
    void applyRejectsDuplicatePendingApplication() {
        customerAndProductAreFound();
        when(applicationRepository.existsByCustomerIdAndProductIdAndStatus(
                1L, 10L, ApplicationStatus.PENDING)).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.apply("amulya", request));

        assertEquals("You already have a pending application for this product", ex.getMessage());
        verifyNoInteractions(eligibilityService);      // stopped before the eligibility check which means the service never caled eligibility service
        verify(applicationRepository, never()).save(any(LoanApplication.class));
    }

    @Test
    void applyRejectsWhenNotEligible() {
        customerAndProductAreFound();
        when(eligibilityService.evaluate(customer, product, request.amount(), request.tenureMonths()))
                .thenReturn(notEligible("Credit score 600 is below the required 650",
                        "Total EMIs would exceed 50% of monthly income"));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.apply("amulya", request));

        assertEquals("Not eligible: Credit score 600 is below the required 650; "
                + "Total EMIs would exceed 50% of monthly income", ex.getMessage());
        verify(applicationRepository, never()).save(any(LoanApplication.class));
    }

    @Test
    void applySavesPendingApplicationWhenEligible() {
        customerAndProductAreFound();
        when(eligibilityService.evaluate(customer, product, request.amount(), request.tenureMonths()))
                .thenReturn(eligible());
        saveReturnsSameEntity();//makes save work
//The service takes the client's request, converts it
// into a LoanApplication entity (adding the customer, product, and PENDING status),
// and stores that entity in applicationRepository.
        ApplicationResponse response = service.apply("amulya", request);
//response is an ApplicationResponse (a DTO—Data Transfer Object) returned to whoever called service.apply(...).
        assertNotNull(response);// applied response comes back;
        ArgumentCaptor<LoanApplication> captor = ArgumentCaptor.forClass(LoanApplication.class);
        //The captor does not store the response.
        // Instead, it captures the LoanApplication entity that the service created internally and passed into applicationRepository.save(...).
        verify(applicationRepository).save(captor.capture());
        LoanApplication saved = captor.getValue();
        assertSame(customer, saved.getCustomer());
        assertSame(product, saved.getProduct());
        assertEquals(0, new BigDecimal("120000").compareTo(saved.getRequestedAmount()));
        assertEquals(12, saved.getTenureMonths().intValue());
        assertEquals(ApplicationStatus.PENDING, saved.getStatus());
    }

    // =====================================================================
    //  getMine() / getPending() / getByStatus()
    // =====================================================================

    @Test
    void getMineReturnsTheCustomersApplications() {
        when(customerProfileService.getEntity("amulya")).thenReturn(customer);
        when(applicationRepository.findByCustomerId(1L)).thenReturn(
                List.of(application(ApplicationStatus.PENDING), application(ApplicationStatus.APPROVED)));

        List<ApplicationResponse> result = service.getMine("amulya");

        assertEquals(2, result.size());
    }

    @Test
    void getPendingAsksForPendingApplications() {
        when(applicationRepository.findByStatus(ApplicationStatus.PENDING))
                .thenReturn(List.of(application(ApplicationStatus.PENDING)));

        List<ApplicationResponse> result = service.getPending();

        assertEquals(1, result.size());
    }

    @Test
    void getByStatusPassesTheStatusToTheRepository() {
        //In this test: there is no database. The mock is told what to answer:
        when(applicationRepository.findByStatus(ApplicationStatus.APPROVED)).thenReturn(
                List.of(application(ApplicationStatus.APPROVED), application(ApplicationStatus.APPROVED)));
//In production: findByStatus(status) is a Spring Data JPA method.
// Spring turns the name into SQL like SELECT * FROM loan_application WHERE status = 'APPROVED'. The database does the filtering.
        List<ApplicationResponse> result = service.getByStatus(ApplicationStatus.APPROVED);
// converts each entity to an ApplicationResponse returns the list
        assertEquals(2, result.size());
    }

    // =====================================================================
    //  review()
    // =====================================================================

    @Test
    void reviewThrowsWhenApplicationNotFound() {
        when(applicationRepository.findById(5L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.review(5L, "officer1",
                        new ReviewRequest(ApplicationStatus.APPROVED, "ok")));

        assertEquals("Application not found: 5", ex.getMessage());
    }

    @Test
    void reviewRejectsAnAlreadyReviewedApplication() {
        when(applicationRepository.findById(5L))
                .thenReturn(Optional.of(application(ApplicationStatus.APPROVED)));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.review(5L, "officer1",
                        new ReviewRequest(ApplicationStatus.REJECTED, "too late")));

        assertEquals("Application is already APPROVED", ex.getMessage());
        verify(applicationRepository, never()).save(any(LoanApplication.class));
    }

    @Test
    void reviewRejectsDecisionOfPending() {
        pendingApplicationIsFound();

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.review(5L, "officer1",
                        new ReviewRequest(ApplicationStatus.PENDING, null)));

        assertEquals("Decision must be APPROVED or REJECTED", ex.getMessage());
    }

    @ParameterizedTest(name = "remarks [{0}] -> rejected")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectingRequiresRemarks(String remarks) {
        pendingApplicationIsFound();

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.review(5L, "officer1",
                        new ReviewRequest(ApplicationStatus.REJECTED, remarks)));
// service code->if (request.decision() == ApplicationStatus.REJECTED
//        && (request.remarks() == null || request.remarks().isBlank())) {
//    throw new BadRequestException("Remarks are required when rejecting");// remarks should not be blank;
//}
        assertEquals("Remarks are required when rejecting", ex.getMessage());
        verify(applicationRepository, never()).save(any(LoanApplication.class));
    }

    @Test
    void cannotApproveWhenNoLongerEligible() {
        LoanApplication pending = pendingApplicationIsFound();
        reEvaluationReturns(pending,
                notEligible("Total EMIs would exceed 50% of monthly income"));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.review(5L, "officer1",
                        new ReviewRequest(ApplicationStatus.APPROVED, "ok")));

        assertEquals("Cannot approve: Total EMIs would exceed 50% of monthly income", ex.getMessage());
        verifyNoInteractions(userRepository);          // stopped before the officer lookup
        verify(applicationRepository, never()).save(any(LoanApplication.class));
    }

    @Test
    void reviewThrowsWhenOfficerNotFound() {
        pendingApplicationIsFound();
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.review(5L, "ghost",
                        new ReviewRequest(ApplicationStatus.REJECTED, "Income proof missing")));

        assertEquals("User not found: ghost", ex.getMessage());
        verify(applicationRepository, never()).save(any(LoanApplication.class));
    }

    @Test
    void reviewApprovesAnEligibleApplication() {
        LoanApplication pending = pendingApplicationIsFound();
        reEvaluationReturns(pending, eligible());
        User officer = new User();
        when(userRepository.findByUsername("officer1")).thenReturn(Optional.of(officer));
        saveReturnsSameEntity();

        service.review(5L, "officer1", new ReviewRequest(ApplicationStatus.APPROVED, "Looks good"));

        assertEquals(ApplicationStatus.APPROVED, pending.getStatus());
        assertEquals("Looks good", pending.getOfficerRemarks());
        assertSame(officer, pending.getReviewedBy());
        assertNotNull(pending.getReviewedAt());
        verify(applicationRepository).save(pending);
    }

    @Test
    void reviewRejectsWithRemarksWithoutCheckingEligibility() {
        LoanApplication pending = pendingApplicationIsFound();
        User officer = new User();
        when(userRepository.findByUsername("officer1")).thenReturn(Optional.of(officer));
        saveReturnsSameEntity();//• entity being saved and returned is the LoanApplication object (pending), not the User (officer).


        service.review(5L, "officer1",
                new ReviewRequest(ApplicationStatus.REJECTED, "Income proof missing"));

        assertEquals(ApplicationStatus.REJECTED, pending.getStatus());
        assertEquals("Income proof missing", pending.getOfficerRemarks());
        assertSame(officer, pending.getReviewedBy());
        assertNotNull(pending.getReviewedAt());
        verifyNoInteractions(eligibilityService);      // rejecting never re-checks eligibility
    }
}