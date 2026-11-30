package com.its.backend.service;

import com.its.backend.enums.PlaceCategory;
import com.its.backend.exception.ExternalServiceException;
import com.its.backend.service.OverpassClient.FetchResult;
import com.its.backend.service.OverpassClient.RawPlace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NearbyPlacesFinderTest {

    private PhotonClient photon;
    private OverpassClient overpass;
    private NearbyPlacesFinder finder;

    @BeforeEach
    void setUp() {
        photon = mock(PhotonClient.class);
        overpass = mock(OverpassClient.class);
        finder = new NearbyPlacesFinder(photon, overpass, true, 30);
    }

    private static RawPlace place(PlaceCategory c, int meters) {
        return new RawPlace(c, c.name(), 28.6, 77.2, meters);
    }

    private static List<RawPlace> everythingExcept(PlaceCategory... missing) {
        Set<PlaceCategory> skip = EnumSet.noneOf(PlaceCategory.class);
        skip.addAll(List.of(missing));
        List<RawPlace> places = new ArrayList<>();
        for (PlaceCategory c : PlaceCategory.values()) {
            if (!skip.contains(c)) {
                places.add(place(c, 500));
            }
        }
        return places;
    }

    @Test
    void whenPhotonAnswersEverythingOverpassIsNeverCalled() {
        when(photon.findNearest(anyDouble(), anyDouble(), any()))
                .thenReturn(new PhotonClient.Answer(everythingExcept(), EnumSet.allOf(PlaceCategory.class)));

        FetchResult result = finder.find(28.6, 77.2);

        assertEquals(PlaceCategory.values().length, result.places().size());
        assertNull(result.warning());
        verify(overpass, never()).fetchNearby(anyDouble(), anyDouble(), any(), anyLong());
        verify(overpass, never()).fetchNearby(anyDouble(), anyDouble());
    }

    @Test
    void overpassOnlyDoubleChecksTheUnsureKindThatPhotonFoundNothingFor() {
        // Photon answered every question but found no metro station (e.g. a small city)
        when(photon.findNearest(anyDouble(), anyDouble(), any()))
                .thenReturn(new PhotonClient.Answer(everythingExcept(PlaceCategory.METRO), EnumSet.allOf(PlaceCategory.class)));
        when(overpass.fetchNearby(anyDouble(), anyDouble(), any(), anyLong()))
                .thenReturn(new FetchResult(List.of(place(PlaceCategory.METRO, 80_000)), null));

        FetchResult result = finder.find(28.6, 77.2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<PlaceCategory>> asked = ArgumentCaptor.forClass(Set.class);
        verify(overpass).fetchNearby(anyDouble(), anyDouble(), asked.capture(), anyLong());
        assertEquals(EnumSet.of(PlaceCategory.METRO), asked.getValue());       // ONLY the metro, not everything again
        assertTrue(result.places().stream().anyMatch(p -> p.category() == PlaceCategory.METRO && p.distanceMeters() == 80_000));
    }

    @Test
    void aSureKindWithNoResultIsTrustedAsNone() {
        // no hospital within the limit: Photon answered "none", so nothing is re-asked from Overpass
        when(photon.findNearest(anyDouble(), anyDouble(), any()))
                .thenReturn(new PhotonClient.Answer(everythingExcept(PlaceCategory.HOSPITAL), EnumSet.allOf(PlaceCategory.class)));

        FetchResult result = finder.find(28.6, 77.2);

        assertTrue(result.places().stream().noneMatch(p -> p.category() == PlaceCategory.HOSPITAL));
        verify(overpass, never()).fetchNearby(anyDouble(), anyDouble(), any(), anyLong());
    }

    @Test
    void ifPhotonIsDownOverpassIsAskedForEverything() {
        when(photon.findNearest(anyDouble(), anyDouble(), any()))
                .thenReturn(new PhotonClient.Answer(List.of(), EnumSet.noneOf(PlaceCategory.class)));
        when(overpass.fetchNearby(anyDouble(), anyDouble(), any(), anyLong()))
                .thenReturn(new FetchResult(everythingExcept(), null));

        FetchResult result = finder.find(28.6, 77.2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<PlaceCategory>> asked = ArgumentCaptor.forClass(Set.class);
        verify(overpass).fetchNearby(anyDouble(), anyDouble(), asked.capture(), anyLong());
        assertEquals(EnumSet.allOf(PlaceCategory.class), asked.getValue());
        assertEquals(PlaceCategory.values().length, result.places().size());
    }

    @Test
    void ifOverpassFailsAfterPhotonAnsweredTheUsableResultIsKeptWithAWarning() {
        when(photon.findNearest(anyDouble(), anyDouble(), any()))
                .thenReturn(new PhotonClient.Answer(everythingExcept(PlaceCategory.METRO), EnumSet.allOf(PlaceCategory.class)));
        when(overpass.fetchNearby(anyDouble(), anyDouble(), any(), anyLong()))
                .thenThrow(new ExternalServiceException("busy"));

        FetchResult result = finder.find(28.6, 77.2);

        assertEquals(PlaceCategory.values().length - 1, result.places().size());
        assertNotNull(result.warning());
        assertTrue(result.warning().contains("Metro station"));
    }

    @Test
    void ifNeitherServiceAnswersItIsReportedAsUnavailable() {
        when(photon.findNearest(anyDouble(), anyDouble(), any()))
                .thenReturn(new PhotonClient.Answer(List.of(), EnumSet.noneOf(PlaceCategory.class)));
        when(overpass.fetchNearby(anyDouble(), anyDouble(), any(), anyLong()))
                .thenThrow(new ExternalServiceException("busy"));

        assertThrows(ExternalServiceException.class, () -> finder.find(28.6, 77.2));
    }

    @Test
    void photonCanBeSwitchedOff() {
        NearbyPlacesFinder overpassOnly = new NearbyPlacesFinder(photon, overpass, false, 30);
        when(overpass.fetchNearby(anyDouble(), anyDouble())).thenReturn(new FetchResult(everythingExcept(), null));

        overpassOnly.find(28.6, 77.2);

        verify(photon, never()).findNearest(anyDouble(), anyDouble(), any());
    }

    @Test
    void stillNeededListsUnansweredKindsAndEmptyUnsureKinds() {
        PhotonClient.Answer answer = new PhotonClient.Answer(
                everythingExcept(PlaceCategory.AIRPORT, PlaceCategory.CAFE),
                EnumSet.complementOf(EnumSet.of(PlaceCategory.ATM)));           // ATM was not answered (its question failed)

        Set<PlaceCategory> needed = NearbyPlacesFinder.stillNeeded(EnumSet.allOf(PlaceCategory.class), answer);

        assertTrue(needed.contains(PlaceCategory.ATM));        // unanswered
        assertTrue(needed.contains(PlaceCategory.AIRPORT));    // unsure kind, nothing found
        assertTrue(!needed.contains(PlaceCategory.CAFE));      // sure kind, answered "none"
        assertEquals(2, needed.size());
    }
}
