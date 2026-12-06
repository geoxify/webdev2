package com.example.webdev2.dto;

import java.math.BigDecimal;

/**
 * Read-only report DTO representing veterinarian workload metrics.
 */
public record VeterinarianWorkloadDTO(
        Long veterinarianId,
        String veterinarianName,
        String specialization,
        String licenseNumber,
        long totalAppointments,
        long scheduledCount,
        BigDecimal totalFeeBilled
) {
}
