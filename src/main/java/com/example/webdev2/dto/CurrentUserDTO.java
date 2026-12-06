package com.example.webdev2.dto;

/**
 * Safe current-user response DTO. Never includes password hashes or session identifiers.
 */
public record CurrentUserDTO(
        Long id,
        String username,
        String displayName,
        String role,
        Long ownerId
) {
}
