package com.example.webdev2.dto;

import java.util.List;

/**
 * Detail response DTO for a veterinary clinic owner including owned pet summaries.
 */
public record OwnerDetailDTO(
        Long id,
        String firstName,
        String lastName,
        String phoneNumber,
        List<PetDTO> pets
) {
}
