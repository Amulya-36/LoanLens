package com.amulya.loaneligibilitysystem.repository;

import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import org.springframework.data.jpa.repository.JpaRepository;

// LoanProductRepository
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanProductRepository extends JpaRepository<LoanProduct, Long> {
    boolean existsByName(String name);
}