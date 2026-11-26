package com.amulya.loaneligibilitysystem.exception;

import com.amulya.loaneligibilitysystem.controller.AuthController;
import com.amulya.loaneligibilitysystem.controller.LoanProductController;
import com.amulya.loaneligibilitysystem.controller.OfficerController;
import com.amulya.loaneligibilitysystem.dto.request.LoanProductRequest;
import com.amulya.loaneligibilitysystem.security.JwtAuthFilter;
import com.amulya.loaneligibilitysystem.service.AuthService;
import com.amulya.loaneligibilitysystem.service.LoanApplicationService;
import com.amulya.loaneligibilitysystem.service.LoanProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = {AuthController.class, LoanProductController.class, OfficerController.class},
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTest {

    private static final String PRODUCT_JSON = """
            {"name":"Home Loan","interestRate":8.5,"minAmount":10000,"maxAmount":500000,
             "minTenureMonths":6,"maxTenureMonths":60,"minCreditScore":650}
            """;

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AuthService authService;
    @MockitoBean private LoanProductService loanProductService;
    @MockitoBean private LoanApplicationService applicationService;

    // Every error should have the same shape: status, error, message
    private void expectError(ResultActions result, HttpStatus status, String message) throws Exception {
        result.andExpect(status().is(status.value()))
                .andExpect(jsonPath("$.status").value(status.value()))
                .andExpect(jsonPath("$.error").value(status.getReasonPhrase()))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    // ---------- Exceptions thrown by your own services ----------

    @Test
    void resourceNotFoundBecomes404() throws Exception {
        when(loanProductService.getById(99L))
                .thenThrow(new ResourceNotFoundException("Loan product not found: 99"));

        expectError(mockMvc.perform(get("/api/products/99")),
                HttpStatus.NOT_FOUND, "Loan product not found: 99");
    }

    @Test
    void badRequestBecomes400() throws Exception {
        when(loanProductService.create(any(LoanProductRequest.class)))
                .thenThrow(new BadRequestException("minAmount cannot exceed maxAmount"));

        expectError(mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON)),
                HttpStatus.BAD_REQUEST, "minAmount cannot exceed maxAmount");
    }

    @Test
    void badCredentialsBecomes401() throws Exception {
        when(authService.login(any()))
                .thenThrow(new BadCredentialsException("Invalid username or password"));

        expectError(mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"amulya\",\"password\":\"wrong-password\"}")),
                HttpStatus.UNAUTHORIZED, "Invalid username or password");
    }

    @Test
    void accessDeniedThrownInsideTheAppBecomes403() throws Exception {
        when(loanProductService.getAll()).thenThrow(new AccessDeniedException("denied"));

        expectError(mockMvc.perform(get("/api/products")),
                HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
    }

    // ---------- Problems with the request itself ----------

    @Test
    void validationFailuresListEveryBadField() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void malformedJsonBecomes400() throws Exception {
        expectError(mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content("{ this is not json")),
                HttpStatus.BAD_REQUEST, "Malformed or unreadable request body");
    }

    @Test
    void aTextWhereANumberIsExpectedBecomes400() throws Exception {
        expectError(mockMvc.perform(get("/api/products/abc")),
                HttpStatus.BAD_REQUEST, "Invalid value for 'id'");
    }

    @Test
    void anUnknownEnumValueBecomes400() throws Exception {
        expectError(mockMvc.perform(get("/officer/applications").param("status", "BOGUS")),
                HttpStatus.BAD_REQUEST, "Invalid value for 'status'");
    }

    @Test
    void aMissingRequestParameterBecomes400() throws Exception {
        expectError(mockMvc.perform(get("/officer/applications")),
                HttpStatus.BAD_REQUEST, "Required parameter 'status' is missing");
    }

    @Test
    void anUnsupportedHttpMethodBecomes405() throws Exception {
        expectError(mockMvc.perform(delete("/api/products/10")),
                HttpStatus.METHOD_NOT_ALLOWED, "Method DELETE is not supported for this endpoint");
    }

    @Test
    void anUnknownUrlBecomes404() throws Exception {
        expectError(mockMvc.perform(get("/no/such/endpoint")),
                HttpStatus.NOT_FOUND, "Endpoint not found");
    }

    // ---------- The safety net ----------

    @Test
    void unexpectedErrorsBecome500WithoutLeakingDetails() throws Exception {
        when(loanProductService.getAll())
                .thenThrow(new IllegalStateException("db password is hunter2"));

        String body = mockMvc.perform(get("/api/products"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Something went wrong"))
                .andReturn().getResponse().getContentAsString();

        assertFalse(body.contains("hunter2"));        // the secret must never reach the client
    }

    @Test
    void aWrongContentTypeBecomes415() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

}