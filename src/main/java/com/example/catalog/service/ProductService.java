package com.example.catalog.service;

import com.example.catalog.dto.ProductRequestDTO;
import com.example.catalog.dto.ProductResponseDTO;
import com.example.catalog.exception.ResourceNotFoundException;
import com.example.catalog.model.Category;
import com.example.catalog.model.Product;
import com.example.catalog.model.ProductStatus;
import com.example.catalog.repository.CategoryRepository;
import com.example.catalog.repository.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    public static final int MAX_PAGE_SIZE = 20;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponseDTO> findAll(Long categoryId, ProductStatus status, Pageable pageable) {
        int requestedSize = pageable.getPageSize();
        int boundedSize = Math.min(Math.max(requestedSize, 1), MAX_PAGE_SIZE);
        Pageable boundedPageable = PageRequest.of(
                Math.max(pageable.getPageNumber(), 0),
                boundedSize,
                pageable.getSort()
        );

        Page<Product> results;
        if (categoryId != null && status != null) {
            results = productRepository.findByFilters(categoryId, status, boundedPageable);
        } else if (categoryId != null) {
            results = productRepository.findByCategoryId(categoryId, boundedPageable);
        } else if (status != null) {
            results = productRepository.findByStatus(status, boundedPageable);
        } else {
            results = productRepository.findAll(boundedPageable);
        }

        return results.map(this::mapToDto);
    }

    @Transactional(readOnly = true)
    public ProductResponseDTO findById(Long id) {
        Product entity = getProductEntity(id);
        return mapToDto(entity);
    }

    @Transactional(readOnly = true)
    public ProductResponseDTO findBySku(String sku) {
        Product entity = productRepository.findBySku(sku.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with SKU: " + sku));
        return mapToDto(entity);
    }

    @Transactional
    public ProductResponseDTO create(ProductRequestDTO dto) {
        Category category = getCategoryEntity(dto.getCategoryId());
        Product entity = new Product();
        populateEntity(entity, dto, category, true);
        Product saved = productRepository.saveAndFlush(entity);
        return mapToDto(saved);
    }

    @Transactional
    public ProductResponseDTO update(Long id, ProductRequestDTO dto) {
        Product entity = getProductEntity(id);
        Category category = getCategoryEntity(dto.getCategoryId());
        populateEntity(entity, dto, category, false);
        Product saved = productRepository.saveAndFlush(entity);
        return mapToDto(saved);
    }

    @Transactional
    public void delete(Long id) {
        Product entity = getProductEntity(id);
        productRepository.delete(entity);
    }

    private void populateEntity(Product entity, ProductRequestDTO dto, Category category, boolean creating) {
        entity.setName(dto.getName().trim());
        entity.setSku(dto.getSku().trim());
        entity.setPrice(dto.getPrice());
        entity.setStockQuantity(dto.getStockQuantity());
        if (dto.getStatus() != null) {
            entity.setStatus(dto.getStatus());
        } else if (creating) {
            entity.setStatus(ProductStatus.ACTIVE);
        }
        entity.setCategory(category);
    }

    private Product getProductEntity(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    private Category getCategoryEntity(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));
    }

    private ProductResponseDTO mapToDto(Product entity) {
        Category category = entity.getCategory();
        return new ProductResponseDTO(
                entity.getId(),
                entity.getName(),
                entity.getSku(),
                entity.getPrice(),
                entity.getStockQuantity(),
                entity.getStatus(),
                category.getId(),
                category.getName()
        );
    }
}
