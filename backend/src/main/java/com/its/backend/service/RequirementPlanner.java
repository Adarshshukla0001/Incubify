package com.its.backend.service;

import com.its.backend.dto.PlanRequest;
import com.its.backend.dto.PlanResultDto;
import com.its.backend.enums.EquipmentLoad;
import com.its.backend.enums.WifiUsage;
import com.its.backend.exception.BadRequestException;
import com.its.backend.model.Amenity;
import com.its.backend.model.Center;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The planner's rulebook (no database, no network): turns a requirement into quantities.
 * Every number comes from a short rule written next to it, so each can be explained.
 * (Phase 4 adds a machine-learning model on top; these rules stay as the baseline and the fallback.)
 */
public final class RequirementPlanner {

    static final int MAX_PEOPLE = 1000;

    static final int SQFT_PER_PERSON = 10;           // proposal rule: workspace = people x 10 sq ft
    static final int SQFT_PER_MEETING_ROOM = 150;    // a room for about 8 people
    static final int SEATS_PER_MEETING_ROOM = 8;
    static final int PEOPLE_PER_AUTO_MEETING_ROOM = 15;
    static final int MAX_AUTO_MEETING_ROOMS = 20;
    static final int MIN_LAB_SQFT = 200;
    static final int LAB_SQFT_PER_PERSON = 15;
    static final int PANTRY_SQFT_PER_PERSON = 4;
    static final int CIRCULATION_PERCENT = 20;       // walkways, doors, passages

    static final int MIN_WIFI_MBPS = 25;
    static final double WIFI_HEADROOM = 1.5;

    static final int BASE_WATTS_PER_PERSON = 300;    // laptop + charger + lighting share
    static final int LAB_WATTS = 2_500;
    static final int MEETING_ROOM_WATTS = 500;
    static final int SOCKETS_PER_MEETING_ROOM = 6;
    static final int LAB_SOCKETS = 12;
    static final int SOCKETS_PER_BOARD = 6;
    static final String BACKUP_MARGIN = "1.25";

    private RequirementPlanner() {
    }

    public static PlanResultDto plan(PlanRequest r) {
        int teams = r.teams();
        int perTeam = r.peoplePerTeam();
        int people = teams * perTeam;
        if (people < 1 || people > MAX_PEOPLE) {
            throw new BadRequestException("Total people (teams x people per team) must be between 1 and " + MAX_PEOPLE);
        }
        WifiUsage wifi = r.wifiUsage() == null ? WifiUsage.NORMAL : r.wifiUsage();
        EquipmentLoad equipment = r.equipment() == null ? EquipmentLoad.NONE : r.equipment();
        boolean lab = Boolean.TRUE.equals(r.needLab());
        boolean cafeteria = Boolean.TRUE.equals(r.needCafeteria());
        boolean parking = Boolean.TRUE.equals(r.needParking());
        boolean allDay = Boolean.TRUE.equals(r.access24x7());
        boolean backupWanted = Boolean.TRUE.equals(r.needPowerBackup());

        List<String> why = new ArrayList<>();
        why.add(teams + " team(s) x " + perTeam + " people = " + people + " people in total.");

        // ---- meeting rooms ----
        boolean suggested = r.meetingRooms() == null;
        int meetingRooms = suggested
                ? (people >= 6 ? Math.min(MAX_AUTO_MEETING_ROOMS, ceilDiv(people, PEOPLE_PER_AUTO_MEETING_ROOM)) : 0)
                : r.meetingRooms();
        why.add(suggested
                ? "Meeting rooms: you did not choose a number, so we suggest 1 room per " + PEOPLE_PER_AUTO_MEETING_ROOM
                + " people (teams of 6 or more) = " + meetingRooms + "."
                : "Meeting rooms: " + meetingRooms + " as you asked.");

        // ---- space ----
        int workspace = people * SQFT_PER_PERSON;
        int meetingSq = meetingRooms * SQFT_PER_MEETING_ROOM;
        int labSq = lab ? Math.max(MIN_LAB_SQFT, people * LAB_SQFT_PER_PERSON) : 0;
        int pantrySq = cafeteria ? people * PANTRY_SQFT_PER_PERSON : 0;
        int subtotal = workspace + meetingSq + labSq + pantrySq;
        int circulation = (int) Math.ceil(subtotal * CIRCULATION_PERCENT / 100.0);
        int total = roundUpToTen(subtotal + circulation);
        why.add("Space: desks " + people + " x " + SQFT_PER_PERSON + " = " + workspace + " sq ft"
                + (meetingSq > 0 ? ", meeting rooms " + meetingRooms + " x " + SQFT_PER_MEETING_ROOM + " = " + meetingSq : "")
                + (labSq > 0 ? ", lab " + labSq : "")
                + (pantrySq > 0 ? ", pantry " + pantrySq : "")
                + ", plus " + CIRCULATION_PERCENT + "% for walkways = " + total + " sq ft in total.");

        // ---- furniture ----
        int chairs = people + meetingRooms * SEATS_PER_MEETING_ROOM;
        int labBenches = lab ? ceilDiv(people, 10) : 0;
        int tables = ceilDiv(people, 2) + meetingRooms;
        why.add("Furniture: 1 chair per person + " + SEATS_PER_MEETING_ROOM + " per meeting room = " + chairs
                + " chairs; 1 table per 2 people + 1 conference table per meeting room = " + tables + " tables.");

        // ---- internet ----
        int minMbps = Math.max(MIN_WIFI_MBPS, people * wifi.getMbpsPerPerson());
        int recommended = (int) Math.ceil(minMbps * WIFI_HEADROOM);
        int accessPoints = ceilDiv(people, wifi.getPeoplePerAccessPoint());
        int wiredPorts = (wifi == WifiUsage.SERVER ? ceilDiv(people * 3, 10) : 0) + (lab ? 6 : 0) + meetingRooms * 2;
        why.add("Internet (" + wifi.name().toLowerCase(Locale.ROOT) + " use): " + people + " x " + wifi.getMbpsPerPerson()
                + " Mbps = " + minMbps + " Mbps minimum (never below " + MIN_WIFI_MBPS + "); ask for about " + recommended
                + " Mbps so it stays fast at peak time; 1 Wi-Fi access point per " + wifi.getPeoplePerAccessPoint()
                + " people = " + accessPoints + ".");

        // ---- power ----
        int watts = people * (BASE_WATTS_PER_PERSON + equipment.getExtraWattsPerPerson())
                + (lab ? LAB_WATTS : 0) + meetingRooms * MEETING_ROOM_WATTS;
        BigDecimal kw = BigDecimal.valueOf(watts, 3);                                   // exact: watts / 1000
        double loadKw = kw.setScale(1, RoundingMode.HALF_UP).doubleValue();
        double backupKva = kw.multiply(new BigDecimal(BACKUP_MARGIN)).setScale(1, RoundingMode.CEILING).doubleValue();
        int sockets = ceilDiv(people * 6, 5) + meetingRooms * SOCKETS_PER_MEETING_ROOM + (lab ? LAB_SOCKETS : 0);
        int boards = ceilDiv(sockets, SOCKETS_PER_BOARD);
        why.add("Electricity: " + people + " x " + (BASE_WATTS_PER_PERSON + equipment.getExtraWattsPerPerson()) + " W"
                + (lab ? " + lab " + LAB_WATTS + " W" : "")
                + (meetingRooms > 0 ? " + meeting rooms " + meetingRooms + " x " + MEETING_ROOM_WATTS + " W" : "")
                + " = about " + loadKw + " kW; sockets = 1.2 per person + room/lab sockets = " + sockets + ".");

        List<String> backupReasons = new ArrayList<>();
        if (backupWanted) {
            backupReasons.add("you marked power backup as a must");
        }
        if (equipment == EquipmentLoad.HEAVY) {
            backupReasons.add("heavy equipment can be damaged by sudden power cuts");
        }
        if (wifi == WifiUsage.SERVER) {
            backupReasons.add("servers must keep running");
        }
        if (allDay) {
            backupReasons.add("24x7 access means work should not stop at night");
        }
        String backupLevel;
        String backupReason;
        if (!backupReasons.isEmpty()) {
            backupLevel = "MUST_HAVE";
            backupReason = "Power backup is a must because " + String.join(", ", backupReasons)
                    + ". Plan a UPS/generator of at least " + backupKva + " kVA with about 2 hours of backup.";
        } else if (people >= 20 || lab) {
            backupLevel = "RECOMMENDED";
            backupReason = "A team of " + people + (lab ? " with a lab" : "")
                    + " loses a lot of work in a power cut. A UPS of about " + backupKva + " kVA is recommended.";
        } else {
            backupLevel = "OPTIONAL";
            backupReason = "A small team can manage with laptop batteries; a " + backupKva + " kVA UPS is optional.";
        }
        why.add("Backup: " + backupLevel.replace('_', ' ').toLowerCase(Locale.ROOT) + " (" + backupKva + " kVA = load x " + BACKUP_MARGIN + ").");

        // ---- extras ----
        int printers = ceilDiv(people, 20);
        int parkingSlots = parking ? ceilDiv(people * 4, 10) : 0;
        int cafeteriaSeats = cafeteria ? ceilDiv(people * 3, 10) : 0;

        // ---- facilities the center must offer (names match the facility list used by search and compare) ----
        List<String> facilities = new ArrayList<>();
        facilities.add(FacilityNames.WIFI);
        if (meetingRooms > 0) {
            facilities.add(FacilityNames.MEETING_ROOMS);
        }
        if (lab) {
            facilities.add(FacilityNames.LABS);
        }
        if ("MUST_HAVE".equals(backupLevel)) {
            facilities.add("Power Backup");
        }
        if (parking) {
            facilities.add("Parking");
        }
        if (cafeteria) {
            facilities.add("Cafeteria");
        }
        if (allDay) {
            facilities.add("24x7 Access");
        }

        List<String> tips = new ArrayList<>();
        if (lab || equipment == EquipmentLoad.HEAVY) {
            tips.add("Heavy equipment and labs produce heat: ask for good air-conditioning or ventilation.");
        }
        if (wifi != WifiUsage.NORMAL) {
            tips.add("Ask the center for a dedicated (not shared) internet line and a backup connection.");
        }
        if (allDay) {
            tips.add("For 24x7 access check security staff, CCTV and an access-card system.");
        }
        tips.add("Allow a few extra desks (about 10-20%) if the team is going to grow during the booking.");

        return new PlanResultDto(teams, perTeam, people,
                new PlanResultDto.Space(workspace, meetingSq, labSq, pantrySq, circulation, total),
                new PlanResultDto.Furniture(chairs, tables, labBenches),
                new PlanResultDto.Internet(wifi.getLabel(), minMbps, recommended, accessPoints, wiredPorts),
                new PlanResultDto.Power(loadKw, sockets, boards, backupKva, backupLevel, backupReason),
                new PlanResultDto.Extras(meetingRooms, printers, parkingSlots, cafeteriaSeats),
                facilities, why, tips, r.monthlyBudget(), null);
    }

    /** How one center matches a plan: seats, space, budget and each required facility. */
    public static PlanResultDto.CenterFit fit(PlanResultDto plan, Center center, BigDecimal budget) {
        List<String> notes = new ArrayList<>();

        Boolean fitsCapacity = null;
        if (center.getSeatingCapacity() != null) {
            fitsCapacity = center.getSeatingCapacity() >= plan.people();
            notes.add(fitsCapacity
                    ? "Seating: " + center.getSeatingCapacity() + " seats cover your " + plan.people() + " people."
                    : "Seating: only " + center.getSeatingCapacity() + " seats for your " + plan.people() + " people.");
        } else {
            notes.add("Seating capacity of this center is not listed.");
        }

        Boolean fitsSpace = null;
        if (center.getAreaSquareFeet() != null) {
            double area = center.getAreaSquareFeet();
            fitsSpace = area >= plan.space().totalSqFt();
            if (fitsSpace) {
                notes.add("Space: " + Math.round(area) + " sq ft is enough for the " + plan.space().totalSqFt() + " sq ft you need.");
            } else if (area >= plan.space().workspaceSqFt()) {
                notes.add("Space: " + Math.round(area) + " sq ft is enough for the desks (" + plan.space().workspaceSqFt()
                        + " sq ft) but not for all extras (" + plan.space().totalSqFt() + " sq ft in total).");
            } else {
                notes.add("Space: " + Math.round(area) + " sq ft is less than even the desk space you need ("
                        + plan.space().workspaceSqFt() + " sq ft).");
            }
        } else {
            notes.add("Area of this center is not listed.");
        }

        Boolean fitsBudget = null;
        if (budget != null && budget.signum() > 0 && center.getMonthlyPrice() != null) {
            fitsBudget = center.getMonthlyPrice().compareTo(budget) <= 0;
            notes.add(fitsBudget ? "Budget: the monthly price is within your budget."
                    : "Budget: the monthly price is above your budget.");
        }

        Set<String> offered = center.getAmenities().stream().map(Amenity::getName).collect(Collectors.toSet());
        List<String> missing = plan.requiredFacilities().stream().filter(f -> !offered.contains(f)).toList();
        int matched = plan.requiredFacilities().size() - missing.size();
        notes.add(missing.isEmpty() ? "Facilities: it offers everything you need."
                : "Facilities: missing " + String.join(", ", missing) + ".");

        return new PlanResultDto.CenterFit(center.getId(), center.getName(), fitsCapacity, fitsSpace, fitsBudget,
                matched, missing, notes);
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }

    private static int roundUpToTen(int value) {
        return ((value + 9) / 10) * 10;
    }
}
