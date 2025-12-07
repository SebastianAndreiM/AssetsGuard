package org.example.userservice.dto;

public record AuthResponse(
        String token,
        UserResponse user
) {}
