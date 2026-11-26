package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.CustomerProfileRequest;
import com.amulya.loaneligibilitysystem.dto.response.CustomerProfileResponse;
import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.CustomerProfileRepository;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerProfileService {

    private final UserRepository userRepository;
    private final CustomerProfileRepository profileRepository;

    @Transactional
    public CustomerProfileResponse save(String username, CustomerProfileRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        CustomerProfile profile = profileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    CustomerProfile created = new CustomerProfile();
                    created.setUser(user);
                    return created;
                });

        profile.setFullName(request.fullName());
        profile.setAge(request.age());
        profile.setMonthlyIncome(request.monthlyIncome());
        profile.setEmploymentType(request.employmentType());
        profile.setExistingEmi(request.existingEmi());

        return toResponse(profileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse getMine(String username) {
        return toResponse(getEntity(username));
    }

    // used by the eligibility and application services
    @Transactional(readOnly = true)
    public CustomerProfile getEntity(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        return profileRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BadRequestException("Please complete your customer profile first"));
    }

    private CustomerProfileResponse toResponse(CustomerProfile p) {
        return new CustomerProfileResponse(p.getId(), p.getFullName(), p.getAge(),
                p.getMonthlyIncome(), p.getEmploymentType(), p.getExistingEmi());
    }
}