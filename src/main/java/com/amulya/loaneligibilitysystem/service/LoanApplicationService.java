package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.dto.request.ReviewRequest;
import com.amulya.loaneligibilitysystem.dto.response.ApplicationResponse;
import com.amulya.loaneligibilitysystem.dto.response.EligibilityResponse;
import com.amulya.loaneligibilitysystem.entity.*;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.LoanApplicationRepository;
import com.amulya.loaneligibilitysystem.repository.LoanProductRepository;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LoanApplicationService {

    private final LoanApplicationRepository applicationRepository;
    private final LoanProductRepository productRepository;
    private final UserRepository userRepository;
    private final CustomerProfileService customerProfileService;
    private final EligibilityService eligibilityService;

    @Transactional
    public ApplicationResponse apply(String username, LoanApplyRequest request) {
        CustomerProfile profile = customerProfileService.getEntity(username);
        LoanProduct product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan product not found: " + request.productId()));

        if (applicationRepository.existsByCustomerIdAndProductIdAndStatus(
                profile.getId(), product.getId(), ApplicationStatus.PENDING)) {
            throw new BadRequestException("You already have a pending application for this product");
        }
//        // LoanApplicationService.apply()
//        if (applicationRepository.existsByCustomerIdAndProductIdAndStatus(
//                profile.getId(), product.getId(),
//                List.of(ApplicationStatus.PENDING, ApplicationStatus.APPROVED))) {
//            throw new BadRequestException("You already have an active application for this product");
//        }

        EligibilityResponse result = eligibilityService.evaluate(
                profile, product, request.amount(), request.tenureMonths());
        if (!result.eligible()) {
            throw new BadRequestException("Not eligible: " + String.join("; ", result.reasons()));
        }

        LoanApplication application = new LoanApplication();
        application.setCustomer(profile);
        application.setProduct(product);
        application.setRequestedAmount(request.amount());
        application.setTenureMonths(request.tenureMonths());
        application.setStatus(ApplicationStatus.PENDING);

        return toResponse(applicationRepository.save(application));
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> getMine(String username) {
        CustomerProfile profile = customerProfileService.getEntity(username);
        return applicationRepository.findByCustomerId(profile.getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> getPending() {
        return applicationRepository.findByStatus(ApplicationStatus.PENDING)
                .stream().map(this::toResponse).toList();
    }
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getByStatus(ApplicationStatus status) {
        return applicationRepository.findByStatus(status)
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public ApplicationResponse review(Long id, String officerUsername, ReviewRequest request) {
        LoanApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));

        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new BadRequestException("Application is already " + application.getStatus());
        }
        if (request.decision() == ApplicationStatus.PENDING) {
            throw new BadRequestException("Decision must be APPROVED or REJECTED");
        }
        if (request.decision() == ApplicationStatus.REJECTED
                && (request.remarks() == null || request.remarks().isBlank())) {
            throw new BadRequestException("Remarks are required when rejecting");
        }
        if (request.decision() == ApplicationStatus.APPROVED) {
            EligibilityResponse result = eligibilityService.evaluate(
                    application.getCustomer(), application.getProduct(),
                    application.getRequestedAmount(), application.getTenureMonths());
            if (!result.eligible()) {
                throw new BadRequestException("Cannot approve: " + String.join("; ", result.reasons()));
            }
        }
        User officer = userRepository.findByUsername(officerUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + officerUsername));

        application.setStatus(request.decision());
        application.setOfficerRemarks(request.remarks());
        application.setReviewedBy(officer);
        application.setReviewedAt(LocalDateTime.now());

        return toResponse(applicationRepository.save(application));
    }

    private ApplicationResponse toResponse(LoanApplication a) {
        return new ApplicationResponse(a.getId(), a.getCustomer().getFullName(),
                a.getProduct().getName(), a.getRequestedAmount(), a.getTenureMonths(),
                a.getStatus(), a.getOfficerRemarks(), a.getAppliedAt(), a.getReviewedAt());
    }
}