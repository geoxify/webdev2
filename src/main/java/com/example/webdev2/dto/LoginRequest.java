package com.example.webdev2.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for JSON session authentication.
 */
public record LoginRequest(
        @NotBlank(message = "username is required")
        @Size(max = 50, message = "username must not exceed 50 characters")
        String username,

        @NotBlank(message = "password is required")
        @Size(max = 128, message = "password must not exceed 128 characters")
        String password
) {
}
