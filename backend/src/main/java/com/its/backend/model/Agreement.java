package com.its.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** The digital agreement of a confirmed booking. The PDF is rendered from this record on demand. */
@Entity
@Table(name = "agreements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Agreement extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @Column(name = "agreement_number", nullable = false, length = 40, unique = true)
    private String agreementNumber;

    /** Exact terms the client accepted (kept even if the standard terms change later). */
    @Column(name = "terms_text", nullable = false, columnDefinition = "text")
    private String termsText;

    @Column(name = "client_accepted_at", nullable = false)
    private LocalDateTime clientAcceptedAt;
}
