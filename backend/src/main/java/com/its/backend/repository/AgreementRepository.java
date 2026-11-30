package com.its.backend.repository;

import com.its.backend.model.Agreement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AgreementRepository extends JpaRepository<Agreement, UUID> {

    Optional<Agreement> findByBooking_Id(UUID bookingId);

    boolean existsByBooking_Id(UUID bookingId);
}
