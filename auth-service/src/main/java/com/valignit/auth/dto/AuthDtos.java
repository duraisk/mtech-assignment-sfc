package com.valignit.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request / response DTOs for the auth API.
 */
public class AuthDtos {

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 32) String username,
            @NotBlank @Size(min = 8, max = 100) String password) { }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password) { }

    public record TokenResponse(
            String token,
            String tokenType,
            long expiresInMs,
            String username) { }

    public record ValidateResponse(
            boolean valid,
            String username,
            String[] roles) { }

    public record ErrorResponse(String message) { }
}
