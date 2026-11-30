package com.its.backend.service;

import com.its.backend.dto.LocalityDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** The cache must never serve data that belongs to another position, another rule version, or is too old. */
class LocalityCacheRulesTest {

    private static final UUID ID = UUID.randomUUID();
    private final LocalityIntelligenceService service =
            new LocalityIntelligenceService(mock(LocalityStore.class), mock(NearbyPlacesFinder.class), 30, 10);

    private static LocalityStore.CenterInfo center(double lat, double lon) {
        return new LocalityStore.CenterInfo(ID, UUID.randomUUID(), true, lat, lon);
    }

    private static Optional<LocalityStore.CachedLocality> cached(LocalDateTime fetchedAt, int version, Double lat, Double lon) {
        LocalityDto dto = new LocalityDto(ID, "OK", fetchedAt, "OSM", "attr", lat, lon, 5.0, 5.0, 5.0,
                List.of(), Map.of(), Map.of(), null);
        return Optional.of(new LocalityStore.CachedLocality(dto, version, lat, lon));
    }

    @Test
    void freshDataForTheSamePlaceIsReused() {
        assertTrue(service.isFresh(cached(LocalDateTime.now().minusDays(2), 2, 28.6315, 77.2167), center(28.6315, 77.2167)));
    }

    @Test
    void aTinyMoveOfThePinStillCountsAsTheSamePlace() {
        // about 10 m
        assertTrue(service.isFresh(cached(LocalDateTime.now(), 2, 28.6315, 77.2167), center(28.63159, 77.2167)));
    }

    @Test
    void movingThePinInvalidatesTheCache() {
        // about 1 km away: the neighbourhood data now describes another place
        assertFalse(service.isFresh(cached(LocalDateTime.now(), 2, 28.6315, 77.2167), center(28.6405, 77.2167)));
    }

    @Test
    void oldDataIsRefreshed() {
        assertFalse(service.isFresh(cached(LocalDateTime.now().minusDays(45), 2, 28.6315, 77.2167), center(28.6315, 77.2167)));
    }

    @Test
    void dataFromAnOlderRuleVersionIsRefreshed() {
        assertFalse(service.isFresh(cached(LocalDateTime.now(), 1, 28.6315, 77.2167), center(28.6315, 77.2167)));
    }

    @Test
    void dataWithoutAKnownPositionIsNeverTrusted() {
        assertFalse(service.isFresh(cached(LocalDateTime.now(), 2, null, null), center(28.6315, 77.2167)));
        assertFalse(service.isFresh(Optional.empty(), center(28.6315, 77.2167)));
    }
}
