package com.its.backend.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cached neighbourhood data of one center. It is filled from OpenStreetMap (Overpass API) and refreshed
 * when older than locality.cache-days, so the external service is called rarely.
 */
@Entity
@Table(name = "locality_intelligence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocalityIntelligence extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "center_id", nullable = false, unique = true)
    private Center center;

    @Column(name = "connectivity_score")
    private Double connectivityScore;

    @Column(name = "infrastructure_score")
    private Double infrastructureScore;

    @Column(name = "overall_score")
    private Double overallScore;

    @Column(name = "source", nullable = false, length = 20)
    @Builder.Default
    private String source = "OSM";

    @Column(name = "fetched_at", nullable = false)
    private LocalDateTime fetchedAt;

    /** The center position this data was fetched for. If the partner moves the pin, the data is out of date. */
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    /** Which version of our search/scoring rules produced this data (old versions are refreshed automatically). */
    @Column(name = "data_version", nullable = false)
    @Builder.Default
    private int dataVersion = 2;

    @OneToMany(mappedBy = "locality", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("category ASC, distanceMeters ASC")
    @Builder.Default
    private List<NearbyPlace> places = new ArrayList<>();
}
