package com.its.backend.dto;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Admin edit: the fields from the admin center form. Anything not sent (null) is left unchanged. */
public record AdminCenterUpdateRequest(
        @NotBlank(message = "Center name is required") @Size(max = 200) String name,
        @Size(max = 10000) String description,
        @Size(max = 500) String address,
        @Size(max = 120) String ownerName,
        @Email(message = "Owner email is not valid") String ownerEmail,
        @Size(max = 30) String ownerPhone,
        @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal monthlyPrice,
        @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal yearlyPrice,
        @Min(1) Integer seatingCapacity,
        @DecimalMin("0.0") Double areaSquareFeet,
        CenterStatus status,
        AvailabilityStatus availabilityStatus) {
}
