package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Request DTO for scheduling a new clinic appointment ({@code POST /api/appointments/book}).
 * Consultation fee and initial status are determined strictly by the server.
 */
public record BookAppointmentRequest(
        @NotNull(message = "petId is required")
        @Min(value = 1, message = "petId must be a positive ID")
        Long petId,

        @NotNull(message = "veterinarianId is required")
        @Min(value = 1, message = "veterinarianId must be a positive ID")
        Long veterinarianId,

        @NotNull(message = "appointmentDate is required")
        LocalDateTime appointmentDate,

        @NotBlank(message = "reasonForVisit is required")
        @Size(min = 3, max = 255, message = "reasonForVisit must be between 3 and 255 characters")
        @Pattern(regexp = "^\\s*\\S.{1,253}\\S\\s*$", message = "reasonForVisit must contain at least 3 non-whitespace characters")
        String reasonForVisit,

        boolean urgent
) {
}
