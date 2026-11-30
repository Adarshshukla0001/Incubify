package com.its.backend.service;

import com.its.backend.dto.PlanRequest;
import com.its.backend.dto.PlanResultDto;
import com.its.backend.dto.ResourcePlanDto;
import com.its.backend.enums.CenterStatus;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Center;
import com.its.backend.repository.CenterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Resource planner: how much furniture, space, internet and power a team of N people needs.
 * Every number comes from a simple rule of thumb (constants below), so it can be explained in one line each.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ResourcePlanningService {

    static final int MAX_PEOPLE = 1000;
    static final int SQFT_PER_PERSON = 10;          // proposal rule: space = people x 10 sq ft
    static final int MBPS_PER_PERSON = 5;           // video calls + cloud tools
    static final int MIN_WIFI_MBPS = 25;
    static final int PEOPLE_PER_ACCESS_POINT = 25;
    static final int OUTLETS_PER_BOARD = 6;
    static final int WATTS_PER_PERSON = 300;        // laptop + monitor + charger + lighting share
    static final double BACKUP_MARGIN = 1.25;
    static final int PEOPLE_PER_MEETING_ROOM = 15;
    static final int PEOPLE_PER_PRINTER = 20;

    private final CenterRepository centerRepository;

    /** Plan for a team, optionally checked against one approved center. */
    public ResourcePlanDto estimate(int people, UUID centerId) {
        ResourcePlanDto plan = plan(people);
        if (centerId == null) {
            return plan;
        }
        Center center = centerRepository.findById(centerId)
                .filter(c -> c.getStatus() == CenterStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        return new ResourcePlanDto(plan.people(), plan.chairs(), plan.tables(), plan.spaceSqFt(), plan.wifiMbps(),
                plan.accessPoints(), plan.powerOutlets(), plan.extensionBoards(), plan.estimatedLoadKw(),
                plan.powerBackupKva(), plan.meetingRooms(), plan.printers(), plan.suggestions(), fit(plan, center));
    }

    /** The full requirement planner (teams, meeting rooms, lab, Wi-Fi level, equipment, backup...). */
    public PlanResultDto estimateRequirement(PlanRequest request) {
        PlanResultDto plan = RequirementPlanner.plan(request);
        if (request.centerId() == null) {
            return plan;
        }
        Center center = centerRepository.findById(request.centerId())
                .filter(c -> c.getStatus() == CenterStatus.APPROVED)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        return plan.withFit(RequirementPlanner.fit(plan, center, request.monthlyBudget()));
    }

    /** The pure calculation (no database): easy to test and to explain. */
    static ResourcePlanDto plan(int people) {
        if (people < 1 || people > MAX_PEOPLE) {
            throw new BadRequestException("people must be between 1 and " + MAX_PEOPLE);
        }
        int chairs = people;                                        // 1 chair per person
        int tables = ceilDiv(people, 2);                            // 1 table per 2 people
        int space = people * SQFT_PER_PERSON;

        int wifi = Math.max(MIN_WIFI_MBPS, people * MBPS_PER_PERSON);
        int accessPoints = ceilDiv(people, PEOPLE_PER_ACCESS_POINT);

        int outlets = ceilDiv(people * 6, 5);                      // 1.2 per person: one each plus 20% spare
        int boards = ceilDiv(outlets, OUTLETS_PER_BOARD);
        double loadKw = round1(people * WATTS_PER_PERSON / 1000.0);
        double backupKva = round1(loadKw * BACKUP_MARGIN);

        int meetingRooms = people >= 6 ? ceilDiv(people, PEOPLE_PER_MEETING_ROOM) : 0;
        int printers = ceilDiv(people, PEOPLE_PER_PRINTER);

        List<String> tips = new ArrayList<>();
        tips.add("Internet: plan about " + MBPS_PER_PERSON + " Mbps per person (minimum " + MIN_WIFI_MBPS
                + " Mbps) and one Wi-Fi access point for every " + PEOPLE_PER_ACCESS_POINT + " people.");
        tips.add("Power: about " + outlets + " sockets (1 per person + 20% spare), roughly " + boards
                + " six-socket extension boards.");
        tips.add(String.format(Locale.ROOT, "Electrical load is about %.1f kW; choose a UPS or generator of at least "
                + "%.1f kVA so work continues during a power cut.", loadKw, backupKva));
        if (meetingRooms > 0) {
            tips.add("Book " + meetingRooms + " meeting room(s) for team and client discussions.");
        }
        tips.add("Allow " + SQFT_PER_PERSON + " sq ft per person; add 20-30% if you also need storage or a lab corner.");

        return new ResourcePlanDto(people, chairs, tables, space, wifi, accessPoints, outlets, boards, loadKw,
                backupKva, meetingRooms, printers, tips, null);
    }

    static ResourcePlanDto.CenterFit fit(ResourcePlanDto plan, Center center) {
        List<String> notes = new ArrayList<>();
        Boolean fitsCapacity = null;
        Boolean fitsArea = null;

        if (center.getSeatingCapacity() != null) {
            fitsCapacity = center.getSeatingCapacity() >= plan.people();
            notes.add(fitsCapacity
                    ? "Seating: " + center.getSeatingCapacity() + " seats cover your team of " + plan.people() + "."
                    : "Seating: only " + center.getSeatingCapacity() + " seats, but your team needs " + plan.people() + ".");
        } else {
            notes.add("Seating capacity of this center is not listed.");
        }
        if (center.getAreaSquareFeet() != null) {
            fitsArea = center.getAreaSquareFeet() >= plan.spaceSqFt();
            notes.add(fitsArea
                    ? "Space: " + Math.round(center.getAreaSquareFeet()) + " sq ft is enough for the " + plan.spaceSqFt()
                    + " sq ft you need."
                    : "Space: " + Math.round(center.getAreaSquareFeet()) + " sq ft is less than the " + plan.spaceSqFt()
                    + " sq ft you need.");
        } else {
            notes.add("Area of this center is not listed.");
        }
        notes.add(center.isInternetWiFi() ? "Wi-Fi is available at this center."
                : "This center does not list Wi-Fi; ask the partner about internet before booking.");
        if (plan.meetingRooms() > 0) {
            notes.add(center.isMeetingRooms() ? "Meeting rooms are available."
                    : "No meeting rooms listed, but you may want " + plan.meetingRooms() + ".");
        }
        return new ResourcePlanDto.CenterFit(center.getId(), center.getName(), fitsCapacity, fitsArea, notes);
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
