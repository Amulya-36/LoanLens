package com.amulya.loaneligibilitysystem.controller;

import com.amulya.loaneligibilitysystem.dto.request.RefreshRequest;
import com.amulya.loaneligibilitysystem.dto.response.AuthResponse;
import com.amulya.loaneligibilitysystem.dto.response.RegisterResponse;
import com.amulya.loaneligibilitysystem.dto.request.LoginRequest;
import com.amulya.loaneligibilitysystem.dto.request.RegisterRequest;
import com.amulya.loaneligibilitysystem.entity.Role;
import com.amulya.loaneligibilitysystem.security.JwtAuthFilter;
import com.amulya.loaneligibilitysystem.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

//import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
//import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
//import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = AuthController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;
    //@MockBean
    @MockitoBean
    private AuthService authService;

    @Test
    void registerReturns201WithTheNewUser() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenReturn(new RegisterResponse(1L, "amulya", "amulya@example.com", Role.CUSTOMER));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"amulya","email":"amulya@example.com","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("amulya"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @ParameterizedTest(name = "username={0}, email={1}, password={2} -> 400")
    @CsvSource({
            "ab,     a@b.com,      password123",   // username shorter than 3
            "amulya, not-an-email, password123",   // invalid email
            "amulya, a@b.com,      short"          // password shorter than 8
    })
    void registerRejectsInvalidInput(String username, String email, String password) throws Exception {
        String body = String.format(
                "{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}", username, email, password);

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);      // invalid input never reaches the service
    }

    @Test
    void loginReturnsTheTokens() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenReturn(
                new AuthResponse("access-jwt", "refresh-uuid", "Bearer", "amulya", Role.CUSTOMER));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"amulya\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-jwt"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-uuid"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void loginRejectsBlankFields() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void refreshPassesTheTokenToTheServiceAndReturnsNewTokens() throws Exception {
        when(authService.refresh(any(RefreshRequest.class))).thenReturn(
                new AuthResponse("new-access", "new-refresh", "Bearer", "amulya", Role.CUSTOMER));

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"old-refresh\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh"));

        ArgumentCaptor<RefreshRequest> captor = ArgumentCaptor.forClass(RefreshRequest.class);
        verify(authService).refresh(captor.capture());
        assertEquals("old-refresh", captor.getValue().refreshToken());     // JSON was mapped correctly
    }

    @Test
    void logoutReturns204AndDeletesTheToken() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"some-refresh\"}"))
                .andExpect(status().isNoContent());

        verify(authService).logout("some-refresh");
    }
}