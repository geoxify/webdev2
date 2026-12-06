package com.example.webdev2.dto;

/**
 * Response DTO exposing the active CSRF header/token metadata for browser clients.
 */
public record CsrfTokenDTO(
        String headerName,
        String parameterName,
        String token
) {
}
