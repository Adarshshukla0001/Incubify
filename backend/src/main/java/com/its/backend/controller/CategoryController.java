package com.its.backend.controller;

import com.its.backend.dto.NamedItemDto;
import com.its.backend.dto.NamedItemRequest;
import com.its.backend.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /** Public. */
    @GetMapping
    public List<NamedItemDto> getAllCategories() {
        return categoryService.getAllCategories();
    }

    /** Public. */
    @GetMapping("/{id}")
    public NamedItemDto getCategoryById(@PathVariable UUID id) {
        return categoryService.getCategoryById(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<NamedItemDto> createCategory(@Valid @RequestBody NamedItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(request));
    }
}
