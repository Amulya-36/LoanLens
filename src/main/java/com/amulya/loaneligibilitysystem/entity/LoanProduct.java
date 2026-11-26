package com.amulya.loaneligibilitysystem.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "loan_products")
@Getter
@Setter
@NoArgsConstructor
public class LoanProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;             // e.g. Home Loan, Personal Loan

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRate; // annual %, e.g. 9.50

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal minAmount;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal maxAmount;

    @Column(nullable = false)
    private Integer minTenureMonths;

    @Column(nullable = false)
    private Integer maxTenureMonths;

    @Column(nullable = false)
    private Integer minCreditScore;
}