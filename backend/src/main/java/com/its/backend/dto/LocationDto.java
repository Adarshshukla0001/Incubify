package com.its.backend.dto;

import com.its.backend.model.Location;

import java.time.LocalDateTime;
import java.util.UUID;

public record LocationDto(UUID id, String city, String state, String country,
                          Double latitude, Double longitude, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static LocationDto from(Location l) {
        return new LocationDto(l.getId(), l.getCity(), l.getState(), l.getCountry(),
                l.getLatitude(), l.getLongitude(), l.getCreatedAt(), l.getUpdatedAt());
    }
}
