package com.its.backend.dto;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.model.Center;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record CenterDto(
        UUID id, String name, String description, String mainImage, List<String> images,
        String address, Double latitude, Double longitude,
        String ownerName, String ownerEmail, String ownerPhone,
        BigDecimal monthlyPrice, BigDecimal yearlyPrice, Integer seatingCapacity, Double areaSquareFeet,
        String duration, boolean internetWiFi, boolean meetingRooms, boolean labsInfrastructure,
        List<AmenitySummary> amenities, List<String> verificationDocuments, double rating, int totalReviews,
        CenterStatus status, AvailabilityStatus availabilityStatus,
        LocalDateTime createdAt, LocalDateTime updatedAt) {

    /**
     * @param includePrivate true only for the owner and admins. Verification documents (ID proofs etc.)
     *                       are private and are never sent to the public.
     */
    public static CenterDto from(Center c, boolean includePrivate) {
        return new CenterDto(
                c.getId(), c.getName(), c.getDescription(), c.getMainImage(), new ArrayList<>(c.getImages()),
                c.getAddress(), c.getLatitude(), c.getLongitude(),
                c.getOwnerName(), c.getOwner().getEmail(), c.getOwnerPhone(),
                c.getMonthlyPrice(), c.getYearlyPrice(), c.getSeatingCapacity(), c.getAreaSquareFeet(),
                c.getDuration(), c.isInternetWiFi(), c.isMeetingRooms(), c.isLabsInfrastructure(),
                c.getAmenities().stream().map(AmenitySummary::from)
                        .sorted(Comparator.comparing(AmenitySummary::name, String.CASE_INSENSITIVE_ORDER)).toList(),
                includePrivate ? new ArrayList<>(c.getVerificationDocuments()) : new ArrayList<>(),
                c.getRating(), c.getTotalReviews(), c.getStatus(), c.getAvailabilityStatus(),
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
