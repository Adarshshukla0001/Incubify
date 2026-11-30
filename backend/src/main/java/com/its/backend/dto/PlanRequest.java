package com.its.backend.dto;

import com.its.backend.enums.EquipmentLoad;
import com.its.backend.enums.WifiUsage;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The client's requirement. Number fields are typed, everything else is a choice, so nothing needs free text.
 * meetingRooms = null means "suggest for me"; 0 means "I do not need any".
 */
public record PlanRequest(
        @NotNull(message = "Number of teams is required")
        @Min(value = 1, message = "At least 1 team") @Max(value = 50, message = "At most 50 teams") Integer teams,
        @NotNull(message = "People per team is required")
        @Min(value = 1, message = "At least 1 person per team") @Max(value = 200, message = "At most 200 people per team") Integer peoplePerTeam,
        @Min(value = 0, message = "Meeting rooms cannot be negative") @Max(value = 20, message = "At most 20 meeting rooms") Integer meetingRooms,
        Boolean needLab,
        WifiUsage wifiUsage,
        EquipmentLoad equipment,
        Boolean needPowerBackup,
        Boolean access24x7,
        Boolean needParking,
        Boolean needCafeteria,
        @DecimalMin(value = "0.0", message = "Budget cannot be negative") BigDecimal monthlyBudget,
        UUID centerId) {
}
