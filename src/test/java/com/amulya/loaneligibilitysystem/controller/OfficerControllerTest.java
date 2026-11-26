package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.ReviewRequest;
import com.amulya.loaneligibilitysystem.dto.response.ApplicationResponse;
import com.amulya.loaneligibilitysystem.entity.ApplicationStatus;
import com.amulya.loaneligibilitysystem.security.JwtAuthFilter;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = OfficerController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class OfficerControllerTest {

    private static final Authentication OFFICER =
            new UsernamePasswordAuthenticationToken("officer1", null, List.of());

    @Autowired private MockMvc mockMvc;
    @MockitoBean
    private LoanApplicationService applicationService;

    private ApplicationResponse applicationResponse(Long id, ApplicationStatus status) {
        return new ApplicationResponse(id, "Test Customer", "Home Loan",
                new BigDecimal("120000"), 12, status, null, null, null);
    }

    @Test
    void pendingReturnsThePendingApplications() throws Exception {
        when(applicationService.getPending())
                .thenReturn(List.of(applicationResponse(5L, ApplicationStatus.PENDING)));

        mockMvc.perform(get("/officer/applications/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void byStatusPassesTheRequestParameterToTheService() throws Exception {
        when(applicationService.getByStatus(ApplicationStatus.APPROVED))
                .thenReturn(List.of(applicationResponse(6L, ApplicationStatus.APPROVED)));

        mockMvc.perform(get("/officer/applications").param("status", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(6));

        verify(applicationService).getByStatus(ApplicationStatus.APPROVED);
    }

    @Test
    void reviewPassesIdOfficerAndDecisionToTheService() throws Exception {
        when(applicationService.review(eq(5L), eq("officer1"), any(ReviewRequest.class)))
                .thenReturn(applicationResponse(5L, ApplicationStatus.APPROVED));

        mockMvc.perform(put("/officer/applications/5/review")
                        .principal(OFFICER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"remarks\":\"Looks good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        ArgumentCaptor<ReviewRequest> captor = ArgumentCaptor.forClass(ReviewRequest.class);
        verify(applicationService).review(eq(5L), eq("officer1"), captor.capture());
        assertEquals(ApplicationStatus.APPROVED, captor.getValue().decision());   // JSON text became the enum
        assertEquals("Looks good", captor.getValue().remarks());
    }
}