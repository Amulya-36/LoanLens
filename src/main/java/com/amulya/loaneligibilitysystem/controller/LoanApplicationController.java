package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.dto.response.ApplicationResponse;
import com.amulya.loaneligibilitysystem.dto.response.EligibilityResponse;
import com.amulya.loaneligibilitysystem.service.EligibilityService;
import com.amulya.loaneligibilitysystem.service.LoanApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/loans")
@RequiredArgsConstructor
public class LoanApplicationController {

    private final EligibilityService eligibilityService;
    private final LoanApplicationService applicationService;

    @PostMapping("/eligibility")
    public EligibilityResponse checkEligibility(@Valid @RequestBody LoanApplyRequest request,
                                                Authentication authentication) {
        return eligibilityService.check(authentication.getName(), request);
    }

    @PostMapping("/apply")
    public ResponseEntity<ApplicationResponse> apply(@Valid @RequestBody LoanApplyRequest request,
                                                     Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(applicationService.apply(authentication.getName(), request));
    }

    @GetMapping("/my")
    public List<ApplicationResponse> myApplications(Authentication authentication) {
        return applicationService.getMine(authentication.getName());
    }
}