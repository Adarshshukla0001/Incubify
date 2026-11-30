package com.its.backend.model;

import com.its.backend.enums.DurationPlan;
import com.its.backend.enums.RequestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** A client's application to join a center. The partner approves/rejects it. */
@Entity
@Table(name = "center_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CenterRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "center_id", nullable = false)
    private Center center;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @Column(name = "note", columnDefinition = "text")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RequestStatus status;

    @Column(name = "startup_name", length = 200)
    private String startupName;

    @Column(name = "industry", length = 100)
    private String industry;

    @Column(name = "startup_description", columnDefinition = "text")
    private String startupDescription;

    @Column(name = "team_size")
    private Integer teamSize;

    @Column(name = "seats_required")
    private Integer seatsRequired;

    @Enumerated(EnumType.STRING)
    @Column(name = "duration", nullable = false, length = 20)
    private DurationPlan duration;

    @Column(name = "preferred_joining_date")
    private LocalDate preferredJoiningDate;

    @Column(name = "additional_requirements", columnDefinition = "text")
    private String additionalRequirements;
}
