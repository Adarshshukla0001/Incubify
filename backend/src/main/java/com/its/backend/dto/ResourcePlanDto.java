package com.its.backend.dto;

import java.util.List;
import java.util.UUID;

/** Result of the resource planner for a team of 'people'. */
public record ResourcePlanDto(
        int people,
        int chairs, int tables, int spaceSqFt,
        int wifiMbps, int accessPoints,
        int powerOutlets, int extensionBoards, double estimatedLoadKw, double powerBackupKva,
        int meetingRooms, int printers,
        List<String> suggestions,
        CenterFit centerFit) {

    /** How a specific center matches the plan (only when a centerId was given). */
    public record CenterFit(UUID centerId, String centerName,
                            Boolean fitsCapacity, Boolean fitsArea, List<String> notes) {
    }
}
