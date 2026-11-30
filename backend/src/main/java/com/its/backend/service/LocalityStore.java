package com.its.backend.service;

import com.its.backend.dto.LocalityDto;
import com.its.backend.enums.CenterStatus;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Center;
import com.its.backend.model.LocalityIntelligence;
import com.its.backend.model.NearbyPlace;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.LocalityIntelligenceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The database side of the locality cache. It is a separate bean so the slow HTTP call to the map service
 * happens OUTSIDE any database transaction (we never hold a connection while waiting for the internet).
 */
@Component
public class LocalityStore {

    /** The few center facts the locality service needs. */
    public record CenterInfo(UUID id, UUID ownerId, boolean approved, Double latitude, Double longitude) {
    }

    /** Cached data together with the facts that tell whether it is still valid. */
    public record CachedLocality(LocalityDto dto, int dataVersion, Double latitude, Double longitude) {
    }

    private final CenterRepository centerRepository;
    private final LocalityIntelligenceRepository localityRepository;
    private final int cacheDays;

    public LocalityStore(CenterRepository centerRepository, LocalityIntelligenceRepository localityRepository,
                         @Value("${locality.cache-days:30}") int cacheDays) {
        this.centerRepository = centerRepository;
        this.localityRepository = localityRepository;
        this.cacheDays = cacheDays;
    }

    @Transactional(readOnly = true)
    public Optional<CenterInfo> centerInfo(UUID centerId) {
        return centerRepository.findById(centerId).map(c -> new CenterInfo(c.getId(), c.getOwner().getId(),
                c.getStatus() == CenterStatus.APPROVED, c.getLatitude(), c.getLongitude()));
    }

    @Transactional(readOnly = true)
    public Optional<CachedLocality> findCached(UUID centerId) {
        return localityRepository.findByCenter_Id(centerId).map(l ->
                new CachedLocality(LocalityDto.from(l, "OK"), l.getDataVersion(), l.getLatitude(), l.getLongitude()));
    }

    /** Insert or replace the cached places of a center. latitude/longitude = the position the data was fetched for. */
    @Transactional
    public LocalityDto save(UUID centerId, List<OverpassClient.RawPlace> places, LocalityScoring.Scores scores,
                            boolean partial, double latitude, double longitude, int dataVersion) {
        Center center = centerRepository.findById(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        LocalityIntelligence locality = localityRepository.findByCenter_Id(centerId)
                .orElseGet(() -> LocalityIntelligence.builder().center(center).build());

        locality.setConnectivityScore(scores.connectivity());
        locality.setInfrastructureScore(scores.infrastructure());
        locality.setOverallScore(scores.overall());
        locality.setSource("OSM");
        locality.setLatitude(latitude);
        locality.setLongitude(longitude);
        locality.setDataVersion(dataVersion);
        // incomplete data is treated as old after one hour (instead of 30 days) so it gets completed soon
        locality.setFetchedAt(partial ? LocalDateTime.now().minusDays(cacheDays).plusHours(1) : LocalDateTime.now());

        locality.getPlaces().clear();                       // orphanRemoval deletes the old rows
        for (OverpassClient.RawPlace p : places) {
            locality.getPlaces().add(NearbyPlace.builder()
                    .locality(locality).category(p.category()).name(p.name())
                    .latitude(p.latitude()).longitude(p.longitude()).distanceMeters(p.distanceMeters())
                    .build());
        }
        return LocalityDto.from(localityRepository.saveAndFlush(locality), "OK");
    }
}
