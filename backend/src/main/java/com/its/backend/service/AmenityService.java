package com.its.backend.service;

import com.its.backend.dto.NamedItemDto;
import com.its.backend.dto.NamedItemRequest;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Amenity;
import com.its.backend.repository.AmenityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AmenityService {

    private final AmenityRepository amenityRepository;

    @Transactional
    public NamedItemDto createAmenity(NamedItemRequest request) {
        String name = request.name().trim();
        if (amenityRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("An amenity named '" + name + "' already exists");
        }
        Amenity amenity = Amenity.builder()
                .name(name)
                .icon(Texts.clean(request.icon()))
                .description(Texts.clean(request.description()))
                .build();
        return NamedItemDto.from(amenityRepository.save(amenity));
    }

    public List<NamedItemDto> getAllAmenities() {
        return amenityRepository.findAll().stream().map(NamedItemDto::from).toList();
    }

    public NamedItemDto getAmenityById(UUID id) {
        return amenityRepository.findById(id).map(NamedItemDto::from)
                .orElseThrow(() -> new ResourceNotFoundException("Amenity not found"));
    }
}
