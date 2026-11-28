package com.amulya.loaneligibilitysystem.config;

import com.amulya.loaneligibilitysystem.controller.*;
import com.amulya.loaneligibilitysystem.entity.Role;
import com.amulya.loaneligibilitysystem.security.CustomUserDetailsService;
import com.amulya.loaneligibilitysystem.security.JwtUtil;
import com.amulya.loaneligibilitysystem.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        AuthController.class, CustomerController.class, LoanApplicationController.class,
        LoanProductController.class, OfficerController.class})
@Import(SecurityConfig.class)            // this time the REAL security rules are switched on
class SecurityRulesTest {

    private static final String TOKEN = "Bearer good-token";

    private static final String PRODUCT_JSON = """
            {"name":"Home Loan","interestRate":8.5,"minAmount":10000,"maxAmount":500000,
             "minTenureMonths":6,"maxTenureMonths":60,"minCreditScore":650}
            """;

    @Autowired private MockMvc mockMvc;

    // The controllers need these, but these tests only look at security, so they are all fakes
    @MockitoBean private AuthService authService;
    @MockitoBean private CustomerProfileService customerProfileService;
    @MockitoBean private EligibilityService eligibilityService;
    @MockitoBean private LoanApplicationService loanApplicationService;
    @MockitoBean private LoanProductService loanProductService;

    // The REAL JwtAuthFilter runs, so its two helpers are fakes that we program
    @MockitoBean private JwtUtil jwtUtil;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    // ---------- Helpers ----------

    // Teaches the fakes: "good-token" is valid and belongs to this user with this role
    private void loggedInAs(String username, Role role) {
        when(jwtUtil.isValid("good-token")).thenReturn(true);
        when(jwtUtil.extractUsername("good-token")).thenReturn(username);
        when(userDetailsService.loadUserByUsername(username)).thenReturn(
                new User(username, "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    // Sends a request with an optional Authorization header
    private ResultActions call(String method, String url, String authorization) throws Exception {
        var builder = request(HttpMethod.valueOf(method), url)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        return mockMvc.perform(builder);
    }

    // =====================================================================
    //  No token -> 401
    // =====================================================================

    @ParameterizedTest(name = "no token: {0} {1} -> 401")
    @CsvSource({
            "GET,  /api/products",
            "GET,  /api/products/10",
            "POST, /api/products",
            "GET,  /api/customer/profile",
            "PUT,  /api/customer/profile",
            "POST, /api/loans/eligibility",
            "POST, /api/loans/apply",
            "GET,  /api/loans/my",
            "GET,  /officer/applications/pending",
            "GET,  /officer/applications?status=PENDING",
            "PUT,  /officer/applications/5/review",
            "GET,  /some/unknown/path"
    })
    void everythingExceptAuthNeedsALogin(String method, String url) throws Exception {
        call(method, url, null).andExpect(status().isUnauthorized());
    }

    // =====================================================================
    //  Wrong role -> 403
    // =====================================================================

    @ParameterizedTest(name = "customer: {0} {1} -> 403")
    @CsvSource({
            "POST, /api/products",
            "GET,  /officer/applications/pending",
            "GET,  /officer/applications?status=PENDING",
            "PUT,  /officer/applications/5/review"
    })
    void customersCannotUseOfficerEndpoints(String method, String url) throws Exception {
        loggedInAs("amulya", Role.CUSTOMER);

        call(method, url, TOKEN).andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "officer: {0} {1} -> 403")
    @CsvSource({
            "GET,  /api/customer/profile",
            "PUT,  /api/customer/profile",
            "POST, /api/loans/eligibility",
            "POST, /api/loans/apply",
            "GET,  /api/loans/my"
    })
    void officersCannotUseCustomerEndpoints(String method, String url) throws Exception {
        loggedInAs("officer1", Role.OFFICER);

        call(method, url, TOKEN).andExpect(status().isForbidden());
    }

    // =====================================================================
    //  Right role -> allowed
    // =====================================================================

    @Test
    void customersCanReadProducts() throws Exception {
        loggedInAs("amulya", Role.CUSTOMER);

        call("GET", "/api/products", TOKEN).andExpect(status().isOk());
    }

    @Test
    void officersCanReadProducts() throws Exception {
        loggedInAs("officer1", Role.OFFICER);

        call("GET", "/api/products", TOKEN).andExpect(status().isOk());
    }

    @Test
    void officersCanCreateProducts() throws Exception {
        loggedInAs("officer1", Role.OFFICER);

        mockMvc.perform(post("/api/products")
                        .header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUCT_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void officersCanSeePendingApplications() throws Exception {
        loggedInAs("officer1", Role.OFFICER);

        call("GET", "/officer/applications/pending", TOKEN).andExpect(status().isOk());
    }

    @Test
    void customersCanSeeTheirOwnApplications() throws Exception {
        loggedInAs("amulya", Role.CUSTOMER);

        call("GET", "/api/loans/my", TOKEN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());          // the fake service returns an empty list
    }

    // =====================================================================
    //  Public endpoints work without a token
    // =====================================================================

    @Test
    void loginIsPublic() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"amulya\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void registerIsPublic() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"amulya\",\"email\":\"amulya@example.com\","
                                + "\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void logoutIsPublic() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"some-refresh\"}"))
                .andExpect(status().isNoContent());
    }
    // The Swagger page and its JSON description must not need a login.
    // This test only looks at SECURITY, not at Swagger itself: in this small test setup the
    // springdoc library is not started, so an allowed request ends in 404 (nothing is there),
    // while a blocked request would end in 401 or 403. So we check: "security let it through".
    @ParameterizedTest(name = "swagger path {0} is not blocked by security")
    @CsvSource({
            "/swagger-ui/index.html",
            "/swagger-ui.html",
            "/v3/api-docs",
            "/v3/api-docs/swagger-config"
    })
    void swaggerPathsArePublic(String url) throws Exception {
        int statusCode = mockMvc.perform(request(HttpMethod.GET, url))
                .andReturn().getResponse().getStatus();

        assertThat(statusCode).isNotIn(401, 403);
    }
    // =====================================================================
    //  How JwtAuthFilter treats tokens
    // =====================================================================

    @Test
    void anInvalidTokenIsTreatedAsNotLoggedIn() throws Exception {
        // jwtUtil.isValid("garbage") is not programmed, so the fake answers false
        call("GET", "/api/products", "Bearer garbage").andExpect(status().isUnauthorized());
    }

    @Test
    void aHeaderWithoutTheBearerPrefixIsIgnored() throws Exception {
        loggedInAs("amulya", Role.CUSTOMER);

        call("GET", "/api/products", "good-token").andExpect(status().isUnauthorized());
    }

    @Test
    void aValidTokenOfADeletedUserStaysLoggedOut() throws Exception {
        when(jwtUtil.isValid("good-token")).thenReturn(true);
        when(jwtUtil.extractUsername("good-token")).thenReturn("ghost");
        when(userDetailsService.loadUserByUsername("ghost"))
                .thenThrow(new UsernameNotFoundException("User not found: ghost"));

        call("GET", "/api/products", TOKEN).andExpect(status().isUnauthorized());
    }

    @Test
    void theUsernameFromTheTokenReachesTheController() throws Exception {
        loggedInAs("amulya", Role.CUSTOMER);

        call("GET", "/api/customer/profile", TOKEN).andExpect(status().isOk());

        verify(customerProfileService).getMine("amulya");     // taken from the token, not from the request
    }
}