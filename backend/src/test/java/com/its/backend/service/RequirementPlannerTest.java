package com.its.backend.service;

import com.its.backend.dto.PlanRequest;
import com.its.backend.dto.PlanResultDto;
import com.its.backend.enums.EquipmentLoad;
import com.its.backend.enums.Role;
import com.its.backend.enums.WifiUsage;
import com.its.backend.exception.BadRequestException;
import com.its.backend.model.Amenity;
import com.its.backend.model.Center;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequirementPlannerTest {

    private static PlanRequest req(int teams, int perTeam, Integer rooms, Boolean lab, WifiUsage wifi, EquipmentLoad equipment,
                                   Boolean backup, Boolean allDay, Boolean parking, Boolean cafeteria) {
        return new PlanRequest(teams, perTeam, rooms, lab, wifi, equipment, backup, allDay, parking, cafeteria, null, null);
    }

    private static PlanRequest simple(int teams, int perTeam) {
        return req(teams, perTeam, null, null, null, null, null, null, null, null);
    }

    @Test
    void threeTeamsOfSixGiveTheExpectedBaseline() {
        PlanResultDto p = RequirementPlanner.plan(simple(3, 6));

        assertEquals(18, p.people());
        assertEquals(2, p.extras().meetingRooms());              // suggested: 1 per 15 people
        assertEquals(180, p.space().workspaceSqFt());            // 18 x 10
        assertEquals(300, p.space().meetingRoomsSqFt());         // 2 x 150
        assertEquals(96, p.space().circulationSqFt());           // 20 % of 480
        assertEquals(580, p.space().totalSqFt());                // 576 rounded up to a multiple of 10
        assertEquals(34, p.furniture().chairs());                // 18 + 2 x 8
        assertEquals(11, p.furniture().tables());                // 9 + 2 conference tables
        assertEquals(90, p.internet().minMbps());                // 18 x 5
        assertEquals(135, p.internet().recommendedMbps());       // x 1.5 headroom
        assertEquals(1, p.internet().accessPoints());
        assertEquals(6.4, p.power().loadKw(), 0.001);            // 18 x 300 W + 2 x 500 W
        assertEquals(8.0, p.power().backupKva(), 0.001);         // x 1.25
        assertEquals(34, p.power().sockets());
        assertEquals("OPTIONAL", p.power().backupLevel());
        assertEquals(List.of(FacilityNames.WIFI, FacilityNames.MEETING_ROOMS), p.requiredFacilities());
    }

    @Test
    void anExplicitZeroMeetingRoomsIsRespected() {
        PlanResultDto p = RequirementPlanner.plan(req(3, 6, 0, null, null, null, null, null, null, null));

        assertEquals(0, p.extras().meetingRooms());
        assertEquals(18, p.furniture().chairs());
        assertEquals(9, p.furniture().tables());
        assertEquals(220, p.space().totalSqFt());                // 180 + 20 % = 216 -> 220
        assertFalse(p.requiredFacilities().contains(FacilityNames.MEETING_ROOMS));
    }

    @Test
    void aLabAddsSpaceBenchesPowerAndAFacility() {
        PlanResultDto p = RequirementPlanner.plan(req(1, 10, null, true, null, null, null, null, null, null));

        assertEquals(200, p.space().labSqFt());                  // never below 200 sq ft
        assertEquals(540, p.space().totalSqFt());                // 100 + 150 + 200 = 450, +90 walkways
        assertEquals(1, p.furniture().labBenches());
        assertEquals(6.0, p.power().loadKw(), 0.001);            // 3000 + 2500 + 500 W
        assertEquals(30, p.power().sockets());                   // 12 + 6 + 12
        assertEquals(8, p.internet().wiredPorts());              // 6 for the lab + 2 for the meeting room
        assertEquals("RECOMMENDED", p.power().backupLevel());
        assertTrue(p.requiredFacilities().contains(FacilityNames.LABS));
    }

    @Test
    void backupBecomesAMustForTheRightReasons() {
        assertEquals("MUST_HAVE", RequirementPlanner.plan(req(1, 5, null, null, null, null, true, null, null, null)).power().backupLevel());
        assertEquals("MUST_HAVE", RequirementPlanner.plan(req(1, 5, null, null, null, EquipmentLoad.HEAVY, null, null, null, null)).power().backupLevel());
        assertEquals("MUST_HAVE", RequirementPlanner.plan(req(1, 5, null, null, WifiUsage.SERVER, null, null, null, null, null)).power().backupLevel());
        assertEquals("MUST_HAVE", RequirementPlanner.plan(req(1, 5, null, null, null, null, null, true, null, null)).power().backupLevel());

        PlanResultDto must = RequirementPlanner.plan(req(1, 5, null, null, null, null, true, true, null, null));
        assertTrue(must.requiredFacilities().contains("Power Backup"));
        assertTrue(must.requiredFacilities().contains("24x7 Access"));
        assertTrue(must.power().backupReason().contains("you marked power backup as a must"));
    }

    @Test
    void biggerTeamsGetRecommendedBackupAndSmallOnesOptional() {
        assertEquals("RECOMMENDED", RequirementPlanner.plan(simple(2, 10)).power().backupLevel());   // 20 people
        assertEquals("OPTIONAL", RequirementPlanner.plan(simple(1, 5)).power().backupLevel());
    }

    @Test
    void wifiNeedGrowsWithUsageLevel() {
        PlanResultDto normal = RequirementPlanner.plan(req(1, 10, null, null, WifiUsage.NORMAL, null, null, null, null, null));
        PlanResultDto heavy = RequirementPlanner.plan(req(1, 10, null, null, WifiUsage.HEAVY, null, null, null, null, null));
        PlanResultDto server = RequirementPlanner.plan(req(1, 10, null, null, WifiUsage.SERVER, null, null, null, null, null));

        assertEquals(50, normal.internet().minMbps());
        assertEquals(100, heavy.internet().minMbps());
        assertEquals(200, server.internet().minMbps());
        assertEquals(300, server.internet().recommendedMbps());
        assertTrue(server.internet().wiredPorts() > normal.internet().wiredPorts());
    }

    @Test
    void accessPointsFollowTheUsageLevel() {
        assertEquals(2, RequirementPlanner.plan(req(1, 40, null, null, WifiUsage.NORMAL, null, null, null, null, null)).internet().accessPoints());
        assertEquals(3, RequirementPlanner.plan(req(1, 40, null, null, WifiUsage.SERVER, null, null, null, null, null)).internet().accessPoints());
    }

    @Test
    void internetNeverDropsBelowTheMinimum() {
        PlanResultDto p = RequirementPlanner.plan(simple(1, 2));
        assertEquals(25, p.internet().minMbps());
        assertEquals(38, p.internet().recommendedMbps());       // 25 x 1.5 rounded up
    }

    @Test
    void heavyEquipmentRaisesTheElectricalLoad() {
        PlanResultDto light = RequirementPlanner.plan(req(1, 10, null, null, null, EquipmentLoad.NONE, null, null, null, null));
        PlanResultDto heavy = RequirementPlanner.plan(req(1, 10, null, null, null, EquipmentLoad.HEAVY, null, null, null, null));

        assertEquals(3.5, light.power().loadKw(), 0.001);        // 10 x 300 + 500 (meeting room)
        assertEquals(7.5, heavy.power().loadKw(), 0.001);        // 10 x 700 + 500
    }

    @Test
    void cafeteriaAndParkingAddSpaceSeatsAndSlots() {
        PlanResultDto p = RequirementPlanner.plan(req(2, 10, 0, null, null, null, null, null, true, true));

        assertEquals(80, p.space().pantrySqFt());                // 20 x 4
        assertEquals(6, p.extras().cafeteriaSeats());            // 30 % of 20
        assertEquals(8, p.extras().parkingSlots());              // 40 % of 20
        assertTrue(p.requiredFacilities().contains("Cafeteria"));
        assertTrue(p.requiredFacilities().contains("Parking"));
    }

    @Test
    void everyNumberComesWithAnExplanation() {
        PlanResultDto p = RequirementPlanner.plan(simple(3, 6));
        assertTrue(p.explanations().get(0).contains("3 team(s) x 6 people = 18"));
        assertTrue(p.explanations().stream().anyMatch(e -> e.startsWith("Space:")));
        assertTrue(p.explanations().stream().anyMatch(e -> e.startsWith("Internet")));
        assertTrue(p.explanations().stream().anyMatch(e -> e.startsWith("Electricity:")));
        assertTrue(p.explanations().stream().anyMatch(e -> e.startsWith("Backup:")));
    }

    @Test
    void rejectsMoreThanAThousandPeople() {
        assertThrows(BadRequestException.class, () -> RequirementPlanner.plan(simple(50, 200)));
        assertEquals(1000, RequirementPlanner.plan(simple(5, 200)).people());
    }

    // ---------- matching one center ----------

    private static Amenity amenity(String name) {
        Amenity a = Amenity.builder().name(name).build();
        a.setId(UUID.randomUUID());
        return a;
    }

    private static Center center(int seats, double area, String price, Amenity... amenities) {
        Center c = TestData.center(TestData.user(Role.PARTNER, "Pat Partner"), price);
        c.setSeatingCapacity(seats);
        c.setAreaSquareFeet(area);
        c.getAmenities().addAll(List.of(amenities));
        return c;
    }

    @Test
    void fitReportsSeatsSpaceBudgetAndMissingFacilities() {
        PlanResultDto plan = RequirementPlanner.plan(simple(3, 6));        // 580 sq ft, needs Wi-Fi + Meeting Rooms
        Center c = center(100, 2000.0, "10000", amenity(FacilityNames.WIFI));

        PlanResultDto.CenterFit fit = RequirementPlanner.fit(plan, c, new BigDecimal("15000"));

        assertEquals(true, fit.fitsCapacity());
        assertEquals(true, fit.fitsSpace());
        assertEquals(true, fit.fitsBudget());
        assertEquals(1, fit.matchedFacilities());
        assertEquals(List.of(FacilityNames.MEETING_ROOMS), fit.missingFacilities());
    }

    @Test
    void fitExplainsWhenOnlyTheDesksFit() {
        PlanResultDto plan = RequirementPlanner.plan(simple(3, 6));        // desks 180 sq ft, total 580 sq ft
        Center c = center(100, 300.0, "20000");

        PlanResultDto.CenterFit fit = RequirementPlanner.fit(plan, c, new BigDecimal("15000"));

        assertEquals(false, fit.fitsSpace());
        assertEquals(false, fit.fitsBudget());
        assertTrue(fit.notes().stream().anyMatch(n -> n.contains("enough for the desks")));
    }

    @Test
    void fitStaysSilentAboutBudgetWhenNoneWasGiven() {
        PlanResultDto.CenterFit fit = RequirementPlanner.fit(RequirementPlanner.plan(simple(1, 5)),
                center(10, 500.0, "10000"), null);
        assertEquals(null, fit.fitsBudget());
    }
}
