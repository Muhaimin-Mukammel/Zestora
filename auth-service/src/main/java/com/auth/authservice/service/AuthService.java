package com.auth.authservice.service;

import com.auth.authservice.dto.LoginResponse;
import com.auth.authservice.dto.LoginRequest;
import com.auth.authservice.dto.RegisterRequest;
import com.auth.authservice.dto.RegisterResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestBody;

public interface AuthService {
    LoginResponse login(@Valid @RequestBody LoginRequest request);
    RegisterResponse register(@Valid @RequestBody RegisterRequest request);
}
