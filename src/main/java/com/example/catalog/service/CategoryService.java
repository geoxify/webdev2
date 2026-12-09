package com.example.catalog.service;

import com.example.catalog.dto.CategoryRequestDTO;
import com.example.catalog.dto.CategoryResponseDTO;
import com.example.catalog.exception.ConflictException;
import com.example.catalog.exception.ResourceNotFoundException;
import com.example.catalog.model.Category;
import com.example.catalog.repository.CategoryRepository;
import com.example.catalog.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponseDTO> findAll() {
        return categoryRepository.findAll()
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponseDTO findById(Long id) {
        Category entity = getCategoryEntity(id);
        return mapToDto(entity);
    }

    @Transactional
    public CategoryResponseDTO create(CategoryRequestDTO dto) {
        Category entity = new Category();
        entity.setName(dto.getName().trim());
        entity.setDescription(normalizeDescription(dto.getDescription()));
        Category saved = categoryRepository.saveAndFlush(entity);
        return mapToDto(saved);
    }

    @Transactional
    public CategoryResponseDTO update(Long id, CategoryRequestDTO dto) {
        Category entity = getCategoryEntity(id);
        entity.setName(dto.getName().trim());
        entity.setDescription(normalizeDescription(dto.getDescription()));
        Category saved = categoryRepository.saveAndFlush(entity);
        return mapToDto(saved);
    }

    @Transactional
    public void delete(Long id) {
        Category entity = getCategoryEntity(id);
        if (productRepository.existsByCategoryId(id)) {
            throw new ConflictException("Category " + id + " cannot be deleted while products are assigned to it");
        }
        categoryRepository.delete(entity);
    }

    private Category getCategoryEntity(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }

    private CategoryResponseDTO mapToDto(Category entity) {
        return new CategoryResponseDTO(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getProducts().size()
        );
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
