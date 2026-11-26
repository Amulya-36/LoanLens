package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.LoanProductRequest;
import com.amulya.loaneligibilitysystem.entity.LoanProduct;
import com.amulya.loaneligibilitysystem.security.JwtAuthFilter;
import com.amulya.loaneligibilitysystem.service.LoanProductService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = LoanProductController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class LoanProductControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean
    private LoanProductService loanProductService;

    private LoanProduct product(Long id, String name) {
        LoanProduct p = new LoanProduct();
        p.setId(id);
        p.setName(name);
        p.setInterestRate(new BigDecimal("8.5"));
        p.setMinAmount(new BigDecimal("10000"));
        p.setMaxAmount(new BigDecimal("500000"));
        p.setMinTenureMonths(6);
        p.setMaxTenureMonths(60);
        p.setMinCreditScore(650);
        return p;
    }

    @Test
    void getAllReturnsTheListOfProducts() throws Exception {
        when(loanProductService.getAll())
                .thenReturn(List.of(product(1L, "Home Loan"), product(2L, "Car Loan")));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Home Loan"))
                .andExpect(jsonPath("$[1].name").value("Car Loan"));
    }

    @Test
    void getByIdReturnsOneProduct() throws Exception {
        when(loanProductService.getById(10L)).thenReturn(product(10L, "Home Loan"));

        mockMvc.perform(get("/api/products/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Home Loan"))
                .andExpect(jsonPath("$.minCreditScore").value(650));
    }

    @Test
    void createMapsTheJsonToARequestAndReturnsTheProduct() throws Exception {
        when(loanProductService.create(any(LoanProductRequest.class)))
                .thenReturn(product(1L, "Home Loan"));

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Home Loan","interestRate":8.5,"minAmount":10000,
                                 "maxAmount":500000,"minTenureMonths":6,"maxTenureMonths":60,
                                 "minCreditScore":650}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Home Loan"));

        ArgumentCaptor<LoanProductRequest> captor = ArgumentCaptor.forClass(LoanProductRequest.class);
        verify(loanProductService).create(captor.capture());
        assertEquals("Home Loan", captor.getValue().name());
        assertEquals(650, captor.getValue().minCreditScore());
        assertEquals(0, new BigDecimal("500000").compareTo(captor.getValue().maxAmount()));
    }
}