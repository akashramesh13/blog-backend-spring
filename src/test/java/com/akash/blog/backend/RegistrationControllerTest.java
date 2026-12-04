package com.akash.blog.backend;

import com.akash.blog.backend.controller.RegistrationController;
import com.akash.blog.backend.entity.User;
import com.akash.blog.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RegistrationControllerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private RegistrationController registrationController;

    @Test
    void registerForcesUserRoleAndUnadmittedStatusEvenWhenSpoofed() {
        User spoofedRequest = new User();
        spoofedRequest.setUsername("newWriter");
        spoofedRequest.setPassword("StrongPass1!");
        spoofedRequest.setRole(User.ROLE_ADMIN);
        spoofedRequest.setAdmitted(true);

        when(userRepository.findByUsername("newWriter")).thenReturn(null);
        when(passwordEncoder.encode("StrongPass1!")).thenReturn("encodedHash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<String> response = registrationController.register(spoofedRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertEquals("newWriter", saved.getUsername());
        assertEquals("encodedHash", saved.getPassword());
        assertEquals(User.ROLE_USER, saved.getRole());
        assertEquals(Boolean.FALSE, saved.getAdmitted());
        assertNotNull(saved.getCreatedAt());
    }
}

