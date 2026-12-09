package com.example.catalog.dto;

/**
 * Response representation of a category.
 */
public record CategoryResponseDTO(
        Long id,
        String name,
        String description,
        int productCount
) {
}
