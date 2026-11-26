package com.amulya.loaneligibilitysystem.repository;

// CustomerProfileRepository
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import com.amulya.loaneligibilitysystem.entity.LoanApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {
    Optional<CustomerProfile> findByUserId(Long userId);
    boolean existsByUserId(Long userId);

}