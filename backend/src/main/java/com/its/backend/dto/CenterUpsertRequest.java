package com.its.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Body for a partner creating or editing their own center. Status/availability/rating cannot be set here. */
public record CenterUpsertRequest(
        @NotBlank(message = "Center name is required") @Size(max = 200, message = "Name must be at most 200 characters") String name,
        @Size(max = 10000, message = "Description is too long") String description,
        String mainImage,
        @Size(max = 30, message = "At most 30 gallery images") List<String> images,
        @Size(max = 500, message = "Address must be at most 500 characters") String address,
        @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90") Double latitude,
        @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180") Double longitude,
        @Size(max = 120) String ownerName,
        @Size(max = 30) String ownerPhone,
        @DecimalMin(value = "0.0", message = "Monthly price cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Monthly price has too many digits") BigDecimal monthlyPrice,
        @DecimalMin(value = "0.0", message = "Yearly price cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Yearly price has too many digits") BigDecimal yearlyPrice,
        @Min(value = 1, message = "Seating capacity must be at least 1")
        @Max(value = 100000, message = "Seating capacity is too large") Integer seatingCapacity,
        @DecimalMin(value = "0.0", message = "Area cannot be negative") Double areaSquareFeet,
        @Size(max = 50) String duration,
        Boolean internetWiFi,
        Boolean meetingRooms,
        Boolean labsInfrastructure,
        @Size(max = 20, message = "At most 20 verification documents") List<String> verificationDocuments,
        @Size(max = 50, message = "At most 50 facilities") List<UUID> amenityIds) {
}
