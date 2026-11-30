package com.its.backend.dto;

import com.its.backend.model.Amenity;
import com.its.backend.model.Category;

import java.time.LocalDateTime;
import java.util.UUID;

/** Shared response for Amenity and Category. */
public record NamedItemDto(UUID id, String name, String icon, String description,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static NamedItemDto from(Amenity a) {
        return new NamedItemDto(a.getId(), a.getName(), a.getIcon(), a.getDescription(),
                a.getCreatedAt(), a.getUpdatedAt());
    }

    public static NamedItemDto from(Category c) {
        return new NamedItemDto(c.getId(), c.getName(), c.getIcon(), c.getDescription(),
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
