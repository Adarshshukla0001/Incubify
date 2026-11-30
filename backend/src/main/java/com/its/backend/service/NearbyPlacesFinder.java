package com.its.backend.service;

import com.its.backend.enums.PlaceCategory;
import com.its.backend.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds the nearest place of every important kind by using two free OpenStreetMap-based services:
 *  1. Photon  - fast, answers "nearest X within N km" in one call (tried first);
 *  2. Overpass - exact and flexible but often busy; asked only for what Photon could not answer,
 *     and for kinds where an empty Photon answer is not trustworthy (see PHOTON_UNSURE).
 * Result: one slow public service being down no longer means "nothing loads".
 */
@Component
public class NearbyPlacesFinder {

    private static final Logger log = LoggerFactory.getLogger(NearbyPlacesFinder.class);

    /** Kinds whose tagging in Photon's index is patchy: if Photon found none, double-check with Overpass. */
    static final Set<PlaceCategory> PHOTON_UNSURE = EnumSet.of(PlaceCategory.BUS_STOP, PlaceCategory.METRO,
            PlaceCategory.RAILWAY_STATION, PlaceCategory.AIRPORT, PlaceCategory.BUSINESS_CENTER);

    private final PhotonClient photon;
    private final OverpassClient overpass;
    private final boolean photonEnabled;
    private final long fallbackMillis;

    public NearbyPlacesFinder(PhotonClient photon, OverpassClient overpass,
                              @Value("${locality.photon-enabled:true}") boolean photonEnabled,
                              @Value("${locality.fallback-max-seconds:30}") int fallbackSeconds) {
        this.photon = photon;
        this.overpass = overpass;
        this.photonEnabled = photonEnabled;
        this.fallbackMillis = fallbackSeconds * 1000L;
    }

    /** @throws ExternalServiceException when no service could answer at all */
    public OverpassClient.FetchResult find(double lat, double lon) {
        if (!photonEnabled) {
            return overpass.fetchNearby(lat, lon);
        }
        Set<PlaceCategory> all = EnumSet.allOf(PlaceCategory.class);
        PhotonClient.Answer fromPhoton = photon.findNearest(lat, lon, all);
        List<OverpassClient.RawPlace> places = new ArrayList<>(fromPhoton.places());

        Set<PlaceCategory> stillNeeded = stillNeeded(all, fromPhoton);
        if (stillNeeded.isEmpty()) {
            return new OverpassClient.FetchResult(OverpassClient.nearestPerCategory(places), null);
        }
        log.info("Photon left {} kind(s) for Overpass: {}", stillNeeded.size(), stillNeeded);

        String warning = null;
        try {
            OverpassClient.FetchResult fromOverpass = overpass.fetchNearby(lat, lon, stillNeeded, fallbackMillis);
            places.addAll(fromOverpass.places());
            warning = fromOverpass.warning();
        } catch (ExternalServiceException e) {
            if (fromPhoton.answered().isEmpty()) {
                throw e;                                          // neither service answered: really unavailable
            }
            String names = stillNeeded.stream().map(PlaceCategory::getLabel).collect(Collectors.joining(", "));
            warning = "Could not double-check these right now: " + names + ". They will be checked again soon.";
        }
        return new OverpassClient.FetchResult(OverpassClient.nearestPerCategory(places), warning);
    }

    /** What Overpass still has to look for: unanswered kinds, plus unsure kinds that Photon found nothing for. */
    static Set<PlaceCategory> stillNeeded(Set<PlaceCategory> wanted, PhotonClient.Answer answer) {
        Set<PlaceCategory> found = answer.places().stream().map(OverpassClient.RawPlace::category)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(PlaceCategory.class)));
        Set<PlaceCategory> needed = EnumSet.noneOf(PlaceCategory.class);
        for (PlaceCategory c : wanted) {
            boolean unanswered = !answer.answered().contains(c);
            boolean unsureAndEmpty = PHOTON_UNSURE.contains(c) && !found.contains(c);
            if (unanswered || unsureAndEmpty) {
                needed.add(c);
            }
        }
        return needed;
    }
}
