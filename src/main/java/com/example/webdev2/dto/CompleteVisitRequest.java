package com.example.webdev2.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request DTO for the atomic visit completion + vaccination administration workflow
 * ({@code POST /api/appointments/{id}/complete-visit}).
 */
public record CompleteVisitRequest(
        @NotBlank(message = "vaccineName is required")
        @Size(max = 100, message = "vaccineName must not exceed 100 characters")
        String vaccineName,

        @NotNull(message = "vaccinationDate is required")
        LocalDate vaccinationDate
) {
}
