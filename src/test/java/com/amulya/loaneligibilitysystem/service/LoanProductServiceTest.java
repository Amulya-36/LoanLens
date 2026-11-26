package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.LoanProductRequest;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.LoanProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanProductServiceTest {

    @Mock private LoanProductRepository loanProductRepository;

    @InjectMocks private LoanProductService service;

    private LoanProductRequest request(String name, String minAmount, String maxAmount,
                                       int minTenure, int maxTenure) {
        return new LoanProductRequest(name, new BigDecimal("8.5"),
                new BigDecimal(minAmount), new BigDecimal(maxAmount),
                minTenure, maxTenure, 650);
    }

    // =====================================================================
    //  getAll() / getById()
    // =====================================================================

    @Test
    void getAllReturnsEveryProduct() {
        List<LoanProduct> products = List.of(new LoanProduct(), new LoanProduct());
        when(loanProductRepository.findAll()).thenReturn(products);

        assertSame(products, service.getAll());
    }

    @Test
    void getByIdReturnsTheProduct() {
        LoanProduct product = new LoanProduct();
        when(loanProductRepository.findById(10L)).thenReturn(Optional.of(product));

        assertSame(product, service.getById(10L));
    }

    @Test
    void getByIdThrowsWhenNotFound() {
        when(loanProductRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.getById(99L));

        assertEquals("Loan product not found: 99", ex.getMessage());
    }

    // =====================================================================
    //  create(): validation rules (boundaries)
    // =====================================================================

    @ParameterizedTest(name = "min amount {0}, max amount {1} -> rejected? {2}")
    @CsvSource({"50001, 50000, true", "50000, 50000, false", "10000, 50000, false"})
    void createChecksMinAmountAgainstMaxAmount(String min, String max, boolean rejected) {
        LoanProductRequest request = request("Home Loan", min, max, 6, 60);

        if (rejected) {
            BadRequestException ex = assertThrows(BadRequestException.class,
                    () -> service.create(request));
            assertEquals("minAmount cannot exceed maxAmount", ex.getMessage());
            verify(loanProductRepository, never()).existsByName(anyString());   // first check stops everything
            verify(loanProductRepository, never()).save(any(LoanProduct.class));
        } else {
            assertDoesNotThrow(() -> service.create(request));
        }
    }

    @ParameterizedTest(name = "min tenure {0}, max tenure {1} -> rejected? {2}")
    @CsvSource({"7, 6, true", "6, 6, false", "6, 60, false"})
    void createChecksMinTenureAgainstMaxTenure(int min, int max, boolean rejected) {
        LoanProductRequest request = request("Home Loan", "10000", "500000", min, max);

        if (rejected) {
            BadRequestException ex = assertThrows(BadRequestException.class,
                    () -> service.create(request));
            assertEquals("minTenureMonths cannot exceed maxTenureMonths", ex.getMessage());
            verify(loanProductRepository, never()).save(any(LoanProduct.class));
        } else {
            assertDoesNotThrow(() -> service.create(request));
        }
    }

    @Test
    void createRejectsADuplicateName() {
        when(loanProductRepository.existsByName("Home Loan")).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.create(request("Home Loan", "10000", "500000", 6, 60)));

        assertEquals("Loan product already exists: Home Loan", ex.getMessage());
        verify(loanProductRepository, never()).save(any(LoanProduct.class));
    }

    // =====================================================================
    //  create(): the happy path
    // =====================================================================

    @Test
    void createSavesTheProductWithEveryFieldFromTheRequest() {
        LoanProductRequest request = request("Home Loan", "10000", "500000", 6, 60);
        when(loanProductRepository.existsByName("Home Loan")).thenReturn(false);
        when(loanProductRepository.save(any(LoanProduct.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LoanProduct result = service.create(request);

        ArgumentCaptor<LoanProduct> captor = ArgumentCaptor.forClass(LoanProduct.class);
        verify(loanProductRepository).save(captor.capture());
        LoanProduct saved = captor.getValue();
        assertEquals("Home Loan", saved.getName());
        assertEquals(request.interestRate(), saved.getInterestRate());
        assertEquals(request.minAmount(), saved.getMinAmount());
        assertEquals(request.maxAmount(), saved.getMaxAmount());
        assertEquals(request.minTenureMonths(), saved.getMinTenureMonths());
        assertEquals(request.maxTenureMonths(), saved.getMaxTenureMonths());
        assertEquals(request.minCreditScore(), saved.getMinCreditScore());
        assertSame(saved, result);                       // the service returns what the repository saved
    }
}