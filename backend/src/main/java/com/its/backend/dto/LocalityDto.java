package com.its.backend.dto;

import com.its.backend.enums.PlaceCategory;
import com.its.backend.model.LocalityIntelligence;
import com.its.backend.model.NearbyPlace;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Neighbourhood information of a center.
 * status: OK (fresh), STALE (old data shown because refreshing failed), UNAVAILABLE (no data and the map
 * service could not be reached), NO_LOCATION (the center has no coordinates).
 * message: a short human-readable reason or note.
 * searchLimitsKm: how far we look for each kind, so "not found" can be shown as "not found within 250 km".
 */
public record LocalityDto(
        UUID centerId, String status, LocalDateTime fetchedAt, String source, String attribution,
        Double latitude, Double longitude,
        Double connectivityScore, Double infrastructureScore, Double overallScore,
        List<PlaceDto> places, Map<PlaceCategory, PlaceDto> nearest,
        Map<PlaceCategory, Integer> searchLimitsKm, String message) {

    public static final String ATTRIBUTION = "Map data \u00a9 OpenStreetMap contributors (via Overpass API)";

    public record PlaceDto(PlaceCategory category, String categoryLabel, String name,
                           double latitude, double longitude, int distanceMeters) {

        public static PlaceDto from(NearbyPlace p) {
            return new PlaceDto(p.getCategory(), p.getCategory().getLabel(), p.getName(),
                    p.getLatitude(), p.getLongitude(), p.getDistanceMeters());
        }
    }

    public static LocalityDto from(LocalityIntelligence l, String status) {
        List<PlaceDto> places = l.getPlaces().stream().map(PlaceDto::from).toList();
        Map<PlaceCategory, PlaceDto> nearest = new LinkedHashMap<>();
        for (PlaceDto p : places) {
            nearest.merge(p.category(), p, (a, b) -> a.distanceMeters() <= b.distanceMeters() ? a : b);
        }
        return new LocalityDto(l.getCenter().getId(), status, l.getFetchedAt(), l.getSource(), ATTRIBUTION,
                l.getCenter().getLatitude(), l.getCenter().getLongitude(),
                l.getConnectivityScore(), l.getInfrastructureScore(), l.getOverallScore(),
                places, nearest, limits(), null);
    }

    /** Answer used when nothing can be shown. */
    public static LocalityDto empty(UUID centerId, Double lat, Double lon, String status, String message) {
        return new LocalityDto(centerId, status, null, "OSM", ATTRIBUTION, lat, lon,
                null, null, null, List.of(), Map.of(), limits(), message);
    }

    public LocalityDto withStatus(String newStatus, String newMessage) {
        return new LocalityDto(centerId, newStatus, fetchedAt, source, attribution, latitude, longitude,
                connectivityScore, infrastructureScore, overallScore, places, nearest, searchLimitsKm, newMessage);
    }

    public LocalityDto withMessage(String newMessage) {
        return withStatus(status, newMessage);
    }

    private static Map<PlaceCategory, Integer> limits() {
        Map<PlaceCategory, Integer> km = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : PlaceCategory.values()) {
            km.put(c, c.getMaxSearchMeters() / 1000);
        }
        return km;
    }
}
