package com.amulya.loaneligibilitysystem.security;

import com.amulya.loaneligibilitysystem.entity.Role;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock private UserRepository userRepository;

    @InjectMocks private CustomUserDetailsService service;

    @Test
    void unknownUserThrows() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        UsernameNotFoundException ex = assertThrows(UsernameNotFoundException.class,
                () -> service.loadUserByUsername("ghost"));

        assertEquals("User not found: ghost", ex.getMessage());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void theRoleBecomesAnAuthorityWithTheRolePrefix(Role role) {
        User user = new User();
        user.setUsername("amulya");
        user.setPassword("ENCODED");
        user.setRole(role);
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("amulya");

        assertEquals("amulya", details.getUsername());
        assertEquals("ENCODED", details.getPassword());
        assertEquals(1, details.getAuthorities().size());
        // hasRole("OFFICER") in SecurityConfig looks for exactly "ROLE_OFFICER"
        assertEquals("ROLE_" + role.name(), details.getAuthorities().iterator().next().getAuthority());
    }
}