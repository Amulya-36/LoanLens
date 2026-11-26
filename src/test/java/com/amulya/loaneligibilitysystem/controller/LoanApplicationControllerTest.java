package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.LoanApplyRequest;
import com.amulya.loaneligibilitysystem.dto.response.ApplicationResponse;
import com.amulya.loaneligibilitysystem.dto.response.EligibilityResponse;
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.security.JwtAuthFilter;
import com.amulya.loaneligibilitysystem.service.EligibilityService;
import com.amulya.loaneligibilitysystem.service.LoanApplicationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = LoanApplicationController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class LoanApplicationControllerTest {

    private static final Authentication AMULYA =
            new UsernamePasswordAuthenticationToken("amulya", null, List.of());

    private static final String LOAN_REQUEST_JSON =
            "{\"productId\":10,\"amount\":120000,\"tenureMonths\":12}";

    @Autowired private MockMvc mockMvc;
    @MockitoBean
    private EligibilityService eligibilityService;
    @MockitoBean
    private LoanApplicationService applicationService;

    private ApplicationResponse applicationResponse(Long id, ApplicationStatus status) {
        return new ApplicationResponse(id, "Test Customer", "Home Loan",
                new BigDecimal("120000"), 12, status, null, null, null);
    }

    @Test
    void eligibilityCheckReturnsTheResultForTheLoggedInUser() throws Exception {
        when(eligibilityService.check(eq("amulya"), any(LoanApplyRequest.class)))
                .thenReturn(new EligibilityResponse(true, 700, new BigDecimal("10000"),
                        new BigDecimal("500000"), new BigDecimal("500000"), BigDecimal.ZERO, List.of()));

        mockMvc.perform(post("/api/loans/eligibility")
                        .principal(AMULYA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOAN_REQUEST_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.reasons").isEmpty())
                .andExpect(jsonPath("$.committedEmi").value(0));

        ArgumentCaptor<LoanApplyRequest> captor = ArgumentCaptor.forClass(LoanApplyRequest.class);
        verify(eligibilityService).check(eq("amulya"), captor.capture());
        assertEquals(10L, captor.getValue().productId());
        assertEquals(12, captor.getValue().tenureMonths());
        assertEquals(0, new BigDecimal("120000").compareTo(captor.getValue().amount()));
    }

    @Test
    void notEligibleIsStillAnHttp200WithTheReasons() throws Exception {
        when(eligibilityService.check(eq("amulya"), any(LoanApplyRequest.class)))
                .thenReturn(new EligibilityResponse(false, 600, new BigDecimal("10000"),
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        List.of("Credit score 600 is below the required 650")));

        mockMvc.perform(post("/api/loans/eligibility")
                        .principal(AMULYA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOAN_REQUEST_JSON))
                .andExpect(status().isOk())                       // a "no" answer is a normal answer
                .andExpect(jsonPath("$.eligible").value(false))
                .andExpect(jsonPath("$.reasons[0]").value("Credit score 600 is below the required 650"));
    }

    @Test
    void applyReturns201WithThePendingApplication() throws Exception {
        when(applicationService.apply(eq("amulya"), any(LoanApplyRequest.class)))
                .thenReturn(applicationResponse(5L, ApplicationStatus.PENDING));

        mockMvc.perform(post("/api/loans/apply")
                        .principal(AMULYA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOAN_REQUEST_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void myApplicationsReturnsTheListForTheLoggedInUser() throws Exception {
        when(applicationService.getMine("amulya")).thenReturn(List.of(
                applicationResponse(5L, ApplicationStatus.PENDING),
                applicationResponse(6L, ApplicationStatus.APPROVED)));

        mockMvc.perform(get("/api/loans/my").principal(AMULYA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].status").value("APPROVED"));
    }
}