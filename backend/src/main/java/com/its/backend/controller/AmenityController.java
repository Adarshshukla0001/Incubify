package com.its.backend.controller;

import com.its.backend.dto.NamedItemDto;
import com.its.backend.dto.NamedItemRequest;
import com.its.backend.service.AmenityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/amenities")
@RequiredArgsConstructor
public class AmenityController {

    private final AmenityService amenityService;

    /** Public. */
    @GetMapping
    public List<NamedItemDto> getAllAmenities() {
        return amenityService.getAllAmenities();
    }

    /** Public. */
    @GetMapping("/{id}")
    public NamedItemDto getAmenityById(@PathVariable UUID id) {
        return amenityService.getAmenityById(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<NamedItemDto> createAmenity(@Valid @RequestBody NamedItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(amenityService.createAmenity(request));
    }
}
