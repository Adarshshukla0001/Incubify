package com.its.backend.dto;

import com.its.backend.enums.DurationPlan;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** The application form a client fills in to request a center. */
public record SubmitCenterRequest(
        @Size(max = 2000) String note,
        @NotBlank(message = "Startup name is required") @Size(max = 200) String startupName,
        @NotBlank(message = "Industry is required") @Size(max = 100) String industry,
        @NotBlank(message = "Startup description is required")
        @Size(max = 300, message = "Description cannot exceed 300 characters") String startupDescription,
        @NotNull(message = "Team size is required") @Min(value = 1, message = "Team size must be at least 1") Integer teamSize,
        @NotNull(message = "Seats required is required") @Min(value = 1, message = "Seats required must be at least 1") Integer seatsRequired,
        @NotNull(message = "Duration is required") DurationPlan duration,
        @NotNull(message = "Preferred joining date is required")
        @FutureOrPresent(message = "Preferred joining date cannot be in the past") LocalDate preferredJoiningDate,
        @Size(max = 2000) String additionalRequirements) {
}
