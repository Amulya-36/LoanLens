package com.amulya.loaneligibilitysystem.service;
import com.amulya.loaneligibilitysystem.dto.request.LoanProductRequest;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.LoanProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LoanProductService {

    private final LoanProductRepository loanProductRepository;

    public List<LoanProduct> getAll() {
        return loanProductRepository.findAll();
    }

    public LoanProduct getById(Long id) {
        return loanProductRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Loan product not found: " + id));
    }

//    public LoanProduct create(LoanProduct product) {
//        if (loanProductRepository.existsByName(product.getName())) {
//            throw new BadRequestException("Loan product already exists: " + product.getName());
//        }
//        return loanProductRepository.save(product);
//    }
public LoanProduct create(LoanProductRequest r) {
    if (r.minAmount().compareTo(r.maxAmount()) > 0)
        throw new BadRequestException("minAmount cannot exceed maxAmount");
    if (r.minTenureMonths() > r.maxTenureMonths())
        throw new BadRequestException("minTenureMonths cannot exceed maxTenureMonths");
    if (loanProductRepository.existsByName(r.name()))
        throw new BadRequestException("Loan product already exists: " + r.name());

    LoanProduct p = new LoanProduct();
    p.setName(r.name());
    p.setInterestRate(r.interestRate());
    p.setMinAmount(r.minAmount());
    p.setMaxAmount(r.maxAmount());
    p.setMinTenureMonths(r.minTenureMonths());
    p.setMaxTenureMonths(r.maxTenureMonths());
    p.setMinCreditScore(r.minCreditScore());
    return loanProductRepository.save(p);
}
}