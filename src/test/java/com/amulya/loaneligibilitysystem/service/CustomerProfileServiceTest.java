package com.amulya.loaneligibilitysystem.service;

import com.amulya.loaneligibilitysystem.dto.request.CustomerProfileRequest;
import com.amulya.loaneligibilitysystem.dto.response.CustomerProfileResponse;
import com.amulya.loaneligibilitysystem.entity.CustomerProfile;
import com.amulya.loaneligibilitysystem.entity.User;
import com.amulya.loaneligibilitysystem.exception.BadRequestException;
import com.amulya.loaneligibilitysystem.exception.ResourceNotFoundException;
import com.amulya.loaneligibilitysystem.repository.CustomerProfileRepository;
import com.amulya.loaneligibilitysystem.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerProfileServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CustomerProfileRepository profileRepository;

    @InjectMocks private CustomerProfileService service;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("amulya");
    }

    private CustomerProfileRequest request() {
        return new CustomerProfileRequest("Test Customer", 30,
                new BigDecimal("100000"), "SALARIED", new BigDecimal("5000"));
    }

    // =====================================================================
    //  save()
    // =====================================================================

    @Test
    void saveThrowsWhenUserNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.save("ghost", request()));

        assertEquals("User not found: ghost", ex.getMessage());
        verify(profileRepository, never()).save(any(CustomerProfile.class));
    }

    @Test
    void saveCreatesAProfileWhenTheUserHasNone() {
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(profileRepository.save(any(CustomerProfile.class))).thenAnswer(invocation -> {
            CustomerProfile p = invocation.getArgument(0);
            p.setId(7L);                                   // the database would assign the id
            return p;
        });

        CustomerProfileResponse response = service.save("amulya", request());

        ArgumentCaptor<CustomerProfile> captor = ArgumentCaptor.forClass(CustomerProfile.class);
        verify(profileRepository).save(captor.capture());
        CustomerProfile saved = captor.getValue();
        assertSame(user, saved.getUser());                 // the new profile belongs to this user
        assertEquals("Test Customer", saved.getFullName());
        assertEquals(30, saved.getAge());
        assertEquals("SALARIED", saved.getEmploymentType());

        assertEquals(new CustomerProfileResponse(7L, "Test Customer", 30,
                new BigDecimal("100000"), "SALARIED", new BigDecimal("5000")), response);
    }

    @Test
    void saveUpdatesTheExistingProfileInsteadOfCreatingANewOne() {
        CustomerProfile existing = new CustomerProfile();
        existing.setId(3L);
        existing.setUser(user);
        existing.setFullName("Old Name");
        existing.setAge(25);
        existing.setMonthlyIncome(new BigDecimal("40000"));
        existing.setEmploymentType("SELF_EMPLOYED");
        existing.setExistingEmi(BigDecimal.ZERO);

        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(existing));
        when(profileRepository.save(existing)).thenReturn(existing);

        CustomerProfileResponse response = service.save("amulya", request());

        verify(profileRepository).save(existing);          // the SAME object was saved: an update, not a duplicate
        assertEquals("Test Customer", existing.getFullName());
        assertEquals(30, existing.getAge());
        assertEquals(new CustomerProfileResponse(3L, "Test Customer", 30,
                new BigDecimal("100000"), "SALARIED", new BigDecimal("5000")), response);
    }

    // =====================================================================
    //  getMine() and getEntity()
    // =====================================================================

    @Test
    void getMineReturnsTheProfileAsAResponse() {
        CustomerProfile profile = new CustomerProfile();
        profile.setId(3L);
        profile.setFullName("Test Customer");
        profile.setAge(30);
        profile.setMonthlyIncome(new BigDecimal("100000"));
        profile.setEmploymentType("SALARIED");
        profile.setExistingEmi(new BigDecimal("5000"));
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile));

        CustomerProfileResponse response = service.getMine("amulya");

        assertEquals(new CustomerProfileResponse(3L, "Test Customer", 30,
                new BigDecimal("100000"), "SALARIED", new BigDecimal("5000")), response);
    }

    @Test
    void getEntityThrowsWhenUserNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.getEntity("ghost"));

        assertEquals("User not found: ghost", ex.getMessage());
        verifyNoInteractions(profileRepository);
    }

    @Test
    void getEntityAsksTheUserToCompleteTheProfileWhenMissing() {
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.empty());

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.getEntity("amulya"));

        assertEquals("Please complete your customer profile first", ex.getMessage());
    }

    @Test
    void getEntityReturnsTheProfile() {
        CustomerProfile profile = new CustomerProfile();
        when(userRepository.findByUsername("amulya")).thenReturn(Optional.of(user));
        when(profileRepository.findByUserId(1L)).thenReturn(Optional.of(profile));

        assertSame(profile, service.getEntity("amulya"));
    }
}