package com.example.catalog.dto;

import com.example.catalog.model.ProductStatus;

import java.math.BigDecimal;

/**
 * Response representation of a product with flattened category metadata.
 */
public record ProductResponseDTO(
        Long id,
        String name,
        String sku,
        BigDecimal price,
        Integer stockQuantity,
        ProductStatus status,
        Long categoryId,
        String categoryName
) {
}
