package com.its.backend.service;

import com.its.backend.dto.ResourcePlanDto;
import com.its.backend.enums.Role;
import com.its.backend.exception.BadRequestException;
import com.its.backend.model.Center;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcePlanningServiceTest {

    @Test
    void followsTheProposalRules() {
        ResourcePlanDto plan = ResourcePlanningService.plan(10);
        assertEquals(10, plan.chairs());          // chairs = people
        assertEquals(5, plan.tables());           // tables = people / 2
        assertEquals(100, plan.spaceSqFt());      // space = people x 10 sq ft
    }

    @Test
    void oddTeamSizesRoundTablesUp() {
        assertEquals(4, ResourcePlanningService.plan(7).tables());
        assertEquals(1, ResourcePlanningService.plan(1).tables());
    }

    @Test
    void wifiAndPowerSuggestionsScaleWithTeamSize() {
        ResourcePlanDto small = ResourcePlanningService.plan(2);
        assertEquals(25, small.wifiMbps());       // never below the 25 Mbps minimum
        assertEquals(1, small.accessPoints());

        ResourcePlanDto team = ResourcePlanningService.plan(10);
        assertEquals(50, team.wifiMbps());        // 5 Mbps per person
        assertEquals(12, team.powerOutlets());    // 1.2 sockets per person
        assertEquals(2, team.extensionBoards());  // six sockets per board
        assertEquals(3.0, team.estimatedLoadKw(), 0.01);
        assertEquals(3.8, team.powerBackupKva(), 0.01);

        ResourcePlanDto big = ResourcePlanningService.plan(60);
        assertEquals(3, big.accessPoints());      // one access point per 25 people
        assertEquals(72, big.powerOutlets());
    }

    @Test
    void meetingRoomsOnlyForBiggerTeams() {
        assertEquals(0, ResourcePlanningService.plan(5).meetingRooms());
        assertEquals(1, ResourcePlanningService.plan(10).meetingRooms());
        assertEquals(3, ResourcePlanningService.plan(40).meetingRooms());
    }

    @Test
    void rejectsImpossibleTeamSizes() {
        assertThrows(BadRequestException.class, () -> ResourcePlanningService.plan(0));
        assertThrows(BadRequestException.class, () -> ResourcePlanningService.plan(-3));
        assertThrows(BadRequestException.class, () -> ResourcePlanningService.plan(1001));
    }

    @Test
    void centerFitReportsTooSmallCenters() {
        Center small = TestData.center(TestData.user(Role.PARTNER, "Pat Partner"), "10000");
        small.setSeatingCapacity(8);
        small.setAreaSquareFeet(80.0);

        ResourcePlanDto.CenterFit fit = ResourcePlanningService.fit(ResourcePlanningService.plan(10), small);

        assertFalse(fit.fitsCapacity());
        assertFalse(fit.fitsArea());
        assertTrue(fit.notes().stream().anyMatch(n -> n.contains("only 8 seats")));
    }

    @Test
    void centerFitReportsBigEnoughCenters() {
        Center big = TestData.center(TestData.user(Role.PARTNER, "Pat Partner"), "10000");
        big.setSeatingCapacity(100);
        big.setAreaSquareFeet(5000.0);
        big.setInternetWiFi(true);

        ResourcePlanDto.CenterFit fit = ResourcePlanningService.fit(ResourcePlanningService.plan(10), big);

        assertTrue(fit.fitsCapacity());
        assertTrue(fit.fitsArea());
    }

    @Test
    void unknownCenterSizeIsReportedNotGuessed() {
        Center unknown = TestData.center(TestData.user(Role.PARTNER, "Pat Partner"), "10000");

        ResourcePlanDto.CenterFit fit = ResourcePlanningService.fit(ResourcePlanningService.plan(10), unknown);

        assertEquals(null, fit.fitsCapacity());
        assertEquals(null, fit.fitsArea());
    }
}
