package com.auth.authservice.service;

import com.auth.authservice.dto.LoginRequest;
import com.auth.authservice.dto.LoginResponse;
import com.auth.authservice.dto.RegisterRequest;
import com.auth.authservice.dto.RegisterResponse;
import com.auth.authservice.entities.User;
import com.auth.authservice.enums.Role;
import com.auth.authservice.enums.Status;
import com.auth.authservice.repository.UserRepository;
import com.auth.authservice.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthServiceImpl authService;

    private LoginRequest loginRequest;
    private RegisterRequest registerRequest;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("testUser@gmail.com", "testUser", "testPass", Role.USER, Status.ACTIVE);

    }


    @Test
    void login_shouldReturnLoginResponse() {
        loginRequest = new LoginRequest("testUser@gmail.com", "testPass");
        when(userRepository.findByEmail("testUser@gmail.com")).thenReturn(Optional.of(user));
        when(jwtTokenProvider.generateToken(user)).thenReturn("mocked.jwt.token");

        LoginResponse response = authService.login(loginRequest);

        assertNotNull(response);
        assertEquals(response.accessToken(), "mocked.jwt.token");
        assertEquals(response.email(), "testUser@gmail.com");
        assertEquals(response.role(), user.getRole());
        assertEquals(response.tokenType(), "Bearer");

        verify(authenticationManager).authenticate(
                new UsernamePasswordAuthenticationToken("testUser@gmail.com",  "testPass")
        );
        verify(jwtTokenProvider).generateToken(user);
    }

    @Test
    void login_shouldThrowExceptionWhenAuthenticationFails(){
        loginRequest = new LoginRequest("testUser@gmail.com",  "testPass");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class, () -> authService.login(loginRequest));
        verify(userRepository, never()).findByEmail(any());
        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    void login_shouldThrowUnauthorizedWhenUserNotFoundAfterAuthentication(){
        loginRequest = new LoginRequest("testUser@gmail.com",  "testPass");
        when(userRepository.findByEmail("testUser@gmail.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(loginRequest)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("Invalid credentials", ex.getReason());
        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    void register_shouldRegisterUser() {
        RegisterRequest request = new RegisterRequest("testUser@gmail.com", "testPass", "testUser", Role.USER);
        when(userRepository.existsByEmail("testUser@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("testPass")).thenReturn("encodedPass");

        RegisterResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("testUser", response.name());
        assertEquals("testUser@gmail.com", response.email());
        assertEquals("USER", response.role());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();
        assertEquals("testUser@gmail.com", savedUser.getEmail());
        assertEquals("testUser", savedUser.getUsername());
        assertEquals("encodedPass", savedUser.getPassword());
        assertEquals(Role.USER, savedUser.getRole());
        assertEquals(Status.ACTIVE, savedUser.getStatus());
    }

    @Test
    void register_shouldThrowConflictWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("testUser@gmail.com", "testPass", "testUser", Role.USER);
        when(userRepository.existsByEmail("testUser@gmail.com")).thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(request)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Email already registered", ex.getReason());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void register_shouldThrowForbiddenWhenRoleIsAdmin() {
        RegisterRequest request = new RegisterRequest("testUser@gmail.com", "testPass", "testUser", Role.ADMIN);
        when(userRepository.existsByEmail("testUser@gmail.com")).thenReturn(false);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(request)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("Cannot register as ADMIN", ex.getReason());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

}