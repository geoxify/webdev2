package com.example.webdev2.dto;

/**
 * Summary response DTO for a veterinary clinic pet owner.
 */
public record OwnerDTO(
        Long id,
        String firstName,
        String lastName,
        String phoneNumber,
        int petCount
) {
}
