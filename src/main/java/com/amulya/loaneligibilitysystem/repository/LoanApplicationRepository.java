package com.amulya.loaneligibilitysystem.repository;

import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.entity.LoanApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoanApplicationRepository extends JpaRepository<LoanApplication, Long> {

    List<LoanApplication> findByCustomerId(Long customerId);

    List<LoanApplication> findByStatus(ApplicationStatus status);
    List<LoanApplication> findByCustomerIdAndStatus(Long customerId, ApplicationStatus status);

    boolean existsByCustomerIdAndProductIdAndStatus(Long customerId, Long productId,
                                                    ApplicationStatus status);
}