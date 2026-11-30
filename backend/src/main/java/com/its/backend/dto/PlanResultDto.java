package com.its.backend.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Everything the planner answers: quantities, the reason for each number, and optionally how a center matches. */
public record PlanResultDto(
        int teams, int peoplePerTeam, int people,
        Space space, Furniture furniture, Internet internet, Power power, Extras extras,
        List<String> requiredFacilities, List<String> explanations, List<String> tips,
        BigDecimal monthlyBudget, CenterFit centerFit) {

    public record Space(int workspaceSqFt, int meetingRoomsSqFt, int labSqFt, int pantrySqFt,
                        int circulationSqFt, int totalSqFt) {
    }

    public record Furniture(int chairs, int tables, int labBenches) {
    }

    public record Internet(String usage, int minMbps, int recommendedMbps, int accessPoints, int wiredPorts) {
    }

    /** backupLevel: MUST_HAVE, RECOMMENDED or OPTIONAL (backupReason says why). */
    public record Power(double loadKw, int sockets, int extensionBoards, double backupKva,
                        String backupLevel, String backupReason) {
    }

    public record Extras(int meetingRooms, int printers, int parkingSlots, int cafeteriaSeats) {
    }

    public record CenterFit(UUID centerId, String centerName,
                            Boolean fitsCapacity, Boolean fitsSpace, Boolean fitsBudget,
                            int matchedFacilities, List<String> missingFacilities, List<String> notes) {
    }

    public PlanResultDto withFit(CenterFit fit) {
        return new PlanResultDto(teams, peoplePerTeam, people, space, furniture, internet, power, extras,
                requiredFacilities, explanations, tips, monthlyBudget, fit);
    }
}
