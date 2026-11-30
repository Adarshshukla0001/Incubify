package com.its.backend.service;

import com.its.backend.dto.LocalityDto;
import com.its.backend.enums.PlaceCategory;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ExternalServiceException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Locality intelligence with a cache that cannot go wrong silently. Saved data is reused only when ALL are true:
 *  - it is younger than locality.cache-days,
 *  - it was built by the current version of our search rules (CURRENT_VERSION),
 *  - it was fetched for the SAME position the center has now (so moving the pin always refreshes it).
 * Otherwise one fresh search is made, scored and stored. If the map service is down, old data is shown as
 * STALE only when it is still for the same position. Nothing is retried for 5 minutes after a failure.
 * Deliberately NOT @Transactional: the internet call must not run inside a database transaction.
 */
@Service
public class LocalityIntelligenceService {

    private static final Logger log = LoggerFactory.getLogger(LocalityIntelligenceService.class);

    /** Bump when the search or scoring rules change; older cached data is then refreshed automatically. */
    static final int CURRENT_VERSION = 2;
    /** Moving the pin by more than this makes saved neighbourhood data invalid. */
    static final int MOVED_METERS = 50;
    private static final int FAILURE_PAUSE_MINUTES = 5;

    private final LocalityStore store;
    private final NearbyPlacesFinder finder;
    private final int cacheDays;
    private final int refreshCooldownMinutes;

    // one lock per center: concurrent first requests trigger a single outside search, not many
    private final Map<UUID, Object> locks = new ConcurrentHashMap<>();
    private final Map<UUID, LocalDateTime> lastFailure = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastFailureReason = new ConcurrentHashMap<>();

    public LocalityIntelligenceService(LocalityStore store, NearbyPlacesFinder finder,
                                       @Value("${locality.cache-days:30}") int cacheDays,
                                       @Value("${locality.refresh-cooldown-minutes:10}") int refreshCooldownMinutes) {
        this.store = store;
        this.finder = finder;
        this.cacheDays = cacheDays;
        this.refreshCooldownMinutes = refreshCooldownMinutes;
    }

    /** Public: neighbourhood of an APPROVED center. */
    public LocalityDto getForCenter(UUID centerId) {
        LocalityStore.CenterInfo info = store.centerInfo(centerId)
                .filter(LocalityStore.CenterInfo::approved)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        return load(info, false);
    }

    /** Admin or the center's owner: search again now (at most once per cooldown period). */
    public LocalityDto refresh(UUID centerId, AuthUser me) {
        LocalityStore.CenterInfo info = store.centerInfo(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (!me.isAdmin() && !info.ownerId().equals(me.id())) {
            throw new ForbiddenException("You can only refresh the locality of your own centers");
        }
        Optional<LocalityStore.CachedLocality> cached = store.findCached(centerId);
        if (cached.isPresent() && samePlace(cached.get(), info) && cached.get().dto().fetchedAt() != null
                && cached.get().dto().fetchedAt().isAfter(LocalDateTime.now().minusMinutes(refreshCooldownMinutes))) {
            throw new ConflictException("Locality data was refreshed a moment ago. Please try again in a few minutes.");
        }
        return load(info, true);
    }

    /**
     * Background preparation (after a center is approved or its pin was moved), so the first client who opens the
     * neighbourhood does not have to wait for the map search.
     */
    @Async
    public void warmUp(UUID centerId) {
        try {
            store.centerInfo(centerId).filter(LocalityStore.CenterInfo::approved).ifPresent(info -> load(info, false));
        } catch (Exception e) {
            log.warn("Locality warm-up for center {} failed: {}", centerId, e.getMessage());
        }
    }

    private LocalityDto load(LocalityStore.CenterInfo info, boolean force) {
        UUID id = info.id();
        if (info.latitude() == null || info.longitude() == null) {
            return LocalityDto.empty(id, null, null, "NO_LOCATION",
                    "This center has no map location yet. The partner should pick the location on the map.");
        }
        Optional<LocalityStore.CachedLocality> cached = store.findCached(id);
        if (!force && isFresh(cached, info)) {
            return cached.get().dto();
        }
        LocalDateTime failedAt = lastFailure.get(id);
        if (!force && failedAt != null && failedAt.isAfter(LocalDateTime.now().minusMinutes(FAILURE_PAUSE_MINUTES))) {
            return fallback(info, cached);                      // the map service failed a moment ago: do not hammer it
        }

        synchronized (locks.computeIfAbsent(id, k -> new Object())) {
            cached = store.findCached(id);                      // someone may have refreshed while we waited
            if (!force && isFresh(cached, info)) {
                return cached.get().dto();
            }
            try {
                OverpassClient.FetchResult fetched = finder.find(info.latitude(), info.longitude());
                LocalityScoring.Scores scores = LocalityScoring.score(nearestDistances(fetched.places()));
                boolean partial = fetched.warning() != null;
                LocalityDto saved = store.save(id, fetched.places(), scores, partial,
                        info.latitude(), info.longitude(), CURRENT_VERSION);
                lastFailure.remove(id);
                lastFailureReason.remove(id);
                return partial ? saved.withMessage(fetched.warning()) : saved;
            } catch (ExternalServiceException e) {
                log.warn("Locality refresh for center {} failed: {}", id, e.getMessage());
                lastFailure.put(id, LocalDateTime.now());
                lastFailureReason.put(id, e.getMessage());
                return fallback(info, cached);
            } catch (DataIntegrityViolationException e) {
                return store.findCached(id).map(LocalityStore.CachedLocality::dto)
                        .orElse(fallback(info, Optional.empty()));
            }
        }
    }

    /** Fresh = young enough AND built by the current rules AND for the position the center has now. */
    boolean isFresh(Optional<LocalityStore.CachedLocality> cached, LocalityStore.CenterInfo info) {
        if (cached.isEmpty()) {
            return false;
        }
        LocalityStore.CachedLocality c = cached.get();
        return c.dto().fetchedAt() != null
                && c.dto().fetchedAt().isAfter(LocalDateTime.now().minusDays(cacheDays))
                && c.dataVersion() == CURRENT_VERSION
                && samePlace(c, info);
    }

    static boolean samePlace(LocalityStore.CachedLocality cached, LocalityStore.CenterInfo info) {
        return cached.latitude() != null && cached.longitude() != null
                && info.latitude() != null && info.longitude() != null
                && GeoUtils.distanceMeters(cached.latitude(), cached.longitude(), info.latitude(), info.longitude())
                <= MOVED_METERS;
    }

    private LocalityDto fallback(LocalityStore.CenterInfo info, Optional<LocalityStore.CachedLocality> cached) {
        String reason = lastFailureReason.getOrDefault(info.id(), "The map service is not reachable right now.");
        // old data is a useful fallback only if it describes the place where the center is NOW
        return cached.filter(c -> samePlace(c, info) && c.dataVersion() == CURRENT_VERSION)
                .map(c -> c.dto().withStatus("STALE", "Showing saved data because the map service did not answer."))
                .orElse(LocalityDto.empty(info.id(), info.latitude(), info.longitude(), "UNAVAILABLE", reason));
    }

    static Map<PlaceCategory, Integer> nearestDistances(List<OverpassClient.RawPlace> places) {
        Map<PlaceCategory, Integer> nearest = new EnumMap<>(PlaceCategory.class);
        for (OverpassClient.RawPlace p : places) {
            nearest.merge(p.category(), p.distanceMeters(), Math::min);
        }
        return nearest;
    }
}
