package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.CustomerProfileRequest;
import com.amulya.loaneligibilitysystem.dto.response.CustomerProfileResponse;
import com.amulya.loaneligibilitysystem.service.CustomerProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerProfileService profileService;

    @PutMapping("/profile")
    public CustomerProfileResponse save(@Valid @RequestBody CustomerProfileRequest request,
                                        Authentication authentication) { // this Authentication is an interface but SpringSecurity writes a implementation class and creates a object to it
        return profileService.save(authentication.getName(), request);
    }

    @GetMapping("/profile")
    public CustomerProfileResponse get(Authentication authentication) {
        return profileService.getMine(authentication.getName());
    }
}