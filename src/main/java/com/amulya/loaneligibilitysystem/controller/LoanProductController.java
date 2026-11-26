package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.LoanProductRequest;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.service.LoanProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class LoanProductController {

    private final LoanProductService loanProductService;

    @GetMapping
    public List<LoanProduct> getAll() {
        return loanProductService.getAll();
    }

    @GetMapping("/{id}")
    public LoanProduct getById(@PathVariable Long id) {
        return loanProductService.getById(id);
    }

    @PostMapping
    public LoanProduct create(@Valid @RequestBody LoanProductRequest request) {
        return loanProductService.create(request);
    }
}