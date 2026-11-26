package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.ReviewRequest;
import com.amulya.loaneligibilitysystem.dto.response.ApplicationResponse;
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.service.LoanApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/officer/applications")
@RequiredArgsConstructor
public class OfficerController {

    private final LoanApplicationService applicationService;

    @GetMapping("/pending")
    public List<ApplicationResponse> pending() {
        return applicationService.getPending();
    }

    @PutMapping("/{id}/review")
    public ApplicationResponse review(@PathVariable Long id,
                                      @Valid @RequestBody ReviewRequest request,
                                      Authentication authentication) {
        return applicationService.review(id, authentication.getName(), request);
    }
    @GetMapping
    public List<ApplicationResponse> byStatus(@RequestParam ApplicationStatus status) {
        return applicationService.getByStatus(status);
    }
}