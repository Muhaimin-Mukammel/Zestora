package com.auth.authservice.dto;

import com.auth.authservice.enums.Role;

public record LoginResponse(
        String accessToken,
        String tokenType,
        Role role,
        String email
){}
