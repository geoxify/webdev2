package com.example.webdev2.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTO representing a scheduled or completed clinic appointment with linked pet,
 * owner, and veterinarian summary fields.
 */
public record AppointmentDTO(
        Long id,
        LocalDateTime appointmentDate,
        String reasonForVisit,
        String status,
        BigDecimal consultationFee,
        Long petId,
        String petName,
        String species,
        Long ownerId,
        String ownerName,
        Long veterinarianId,
        String veterinarianName,
        String specialization
) {
}
