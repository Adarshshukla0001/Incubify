package com.its.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Shared body for creating an Amenity or a Category. */
public record NamedItemRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @Size(max = 100) String icon,
        @Size(max = 2000) String description) {
}
