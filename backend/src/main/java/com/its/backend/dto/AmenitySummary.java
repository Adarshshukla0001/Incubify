package com.its.backend.dto;

import com.its.backend.model.Amenity;

import java.util.UUID;

/** Small version of a facility, embedded in center responses. */
public record AmenitySummary(UUID id, String name, String icon) {

    public static AmenitySummary from(Amenity a) {
        return new AmenitySummary(a.getId(), a.getName(), a.getIcon());
    }
}
