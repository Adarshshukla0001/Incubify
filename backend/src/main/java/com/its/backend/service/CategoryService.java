package com.its.backend.service;

import com.its.backend.dto.NamedItemDto;
import com.its.backend.dto.NamedItemRequest;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Category;
import com.its.backend.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @Transactional
    public NamedItemDto createCategory(NamedItemRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A category named '" + name + "' already exists");
        }
        Category category = Category.builder()
                .name(name)
                .icon(Texts.clean(request.icon()))
                .description(Texts.clean(request.description()))
                .build();
        return NamedItemDto.from(categoryRepository.save(category));
    }

    public List<NamedItemDto> getAllCategories() {
        return categoryRepository.findAll().stream().map(NamedItemDto::from).toList();
    }

    public NamedItemDto getCategoryById(UUID id) {
        return categoryRepository.findById(id).map(NamedItemDto::from)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }
}
