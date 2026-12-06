package com.example.webdev2.dto;

import java.time.LocalDate;

/**
 * Response DTO representing a pet vaccination record.
 */
public record VaccinationRecordDTO(
        Long id,
        String vaccineName,
        LocalDate vaccinationDate,
        Long petId
) {
}
