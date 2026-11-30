package com.its.backend.model;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "centers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Center extends BaseEntity {

    /** The partner (user with role PARTNER) who listed this center. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "main_image", columnDefinition = "text")
    private String mainImage;

    /** Gallery images: one row per image in center_images, kept in order. */
    @ElementCollection
    @CollectionTable(name = "center_images", joinColumns = @JoinColumn(name = "center_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "image_url", nullable = false, columnDefinition = "text")
    @BatchSize(size = 50)
    @Builder.Default
    private List<String> images = new ArrayList<>();

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    /** Public contact details shown to clients (may differ from the partner's login account). */
    @Column(name = "owner_name", length = 120)
    private String ownerName;

    @Column(name = "owner_phone", length = 30)
    private String ownerPhone;

    @Column(name = "monthly_price", precision = 12, scale = 2)
    private BigDecimal monthlyPrice;

    @Column(name = "yearly_price", precision = 12, scale = 2)
    private BigDecimal yearlyPrice;

    @Column(name = "seating_capacity")
    private Integer seatingCapacity;

    @Column(name = "area_square_feet")
    private Double areaSquareFeet;

    @Column(name = "duration", length = 50)
    private String duration;

    @Column(name = "internet_wifi", nullable = false)
    private boolean internetWiFi;

    @Column(name = "meeting_rooms", nullable = false)
    private boolean meetingRooms;

    @Column(name = "labs_infrastructure", nullable = false)
    private boolean labsInfrastructure;

    /** Facilities offered (many-to-many through the center_amenities table). */
    @ManyToMany
    @JoinTable(name = "center_amenities",
            joinColumns = @JoinColumn(name = "center_id"),
            inverseJoinColumns = @JoinColumn(name = "amenity_id"))
    @BatchSize(size = 50)
    @Builder.Default
    private Set<Amenity> amenities = new LinkedHashSet<>();

    /** Private documents used by the admin to verify the center. */
    @ElementCollection
    @CollectionTable(name = "center_verification_documents", joinColumns = @JoinColumn(name = "center_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "document_url", nullable = false, columnDefinition = "text")
    @BatchSize(size = 50)
    @Builder.Default
    private List<String> verificationDocuments = new ArrayList<>();

    /** Average of all reviews (recomputed whenever a review is added). */
    @Column(name = "rating", nullable = false)
    @Builder.Default
    private double rating = 0.0;

    @Column(name = "total_reviews", nullable = false)
    @Builder.Default
    private int totalReviews = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CenterStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false, length = 20)
    private AvailabilityStatus availabilityStatus;
}
