package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.CustomerProfileRequest;
import com.amulya.loaneligibilitysystem.dto.response.CustomerProfileResponse;
import com.amulya.loaneligibilitysystem.security.JwtAuthFilter;
import com.amulya.loaneligibilitysystem.service.CustomerProfileService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
//import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
//import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = CustomerController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class CustomerControllerTest {

    // Stands in for "the logged-in user": authentication.getName() returns "amulya"
    private static final Authentication AMULYA =
            new UsernamePasswordAuthenticationToken("amulya", null, List.of());

    @Autowired private MockMvc mockMvc;
    @MockitoBean
    private CustomerProfileService profileService;

    private CustomerProfileResponse profileResponse() {
        return new CustomerProfileResponse(3L, "Test Customer", 30,
                new BigDecimal("100000"), "SALARIED", new BigDecimal("5000"));
    }

    @Test
    void getProfileReturnsTheProfileOfTheLoggedInUser() throws Exception {
        when(profileService.getMine("amulya")).thenReturn(profileResponse());   // only matches "amulya"

        mockMvc.perform(get("/api/customer/profile").principal(AMULYA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Test Customer"))
                .andExpect(jsonPath("$.age").value(30))
                .andExpect(jsonPath("$.monthlyIncome").value(100000))
                .andExpect(jsonPath("$.employmentType").value("SALARIED"));
    }

    @Test
    void putProfileSavesUnderTheLoggedInUsername() throws Exception {
        when(profileService.save(eq("amulya"), any(CustomerProfileRequest.class)))
                .thenReturn(profileResponse());

        mockMvc.perform(put("/api/customer/profile")
                        .principal(AMULYA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Test Customer","age":30,"monthlyIncome":100000,
                                 "employmentType":"SALARIED","existingEmi":5000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Test Customer"));

        ArgumentCaptor<CustomerProfileRequest> captor =
                ArgumentCaptor.forClass(CustomerProfileRequest.class);
        verify(profileService).save(eq("amulya"), captor.capture());
        assertEquals("Test Customer", captor.getValue().fullName());
        assertEquals(30, captor.getValue().age());
        assertEquals(0, new BigDecimal("100000").compareTo(captor.getValue().monthlyIncome()));
    }
}