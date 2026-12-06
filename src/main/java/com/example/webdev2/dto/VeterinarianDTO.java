package com.example.webdev2.dto;

/**
 * Response DTO representing a clinic veterinarian without exposing JPA entity collections.
 */
public record VeterinarianDTO(
        Long id,
        String firstName,
        String lastName,
        String specialization,
        String licenseNumber
) {
}
