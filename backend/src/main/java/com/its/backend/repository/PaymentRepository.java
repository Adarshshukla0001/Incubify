package com.its.backend.repository;

import com.its.backend.model.Payment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    @EntityGraph(attributePaths = {"booking"})
    Optional<Payment> findById(UUID id);

    List<Payment> findByBooking_IdOrderByCreatedAtDesc(UUID bookingId);

    Optional<Payment> findFirstByBooking_IdOrderByCreatedAtDesc(UUID bookingId);
}
