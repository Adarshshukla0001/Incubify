package com.its.backend.repository;

import com.its.backend.enums.BookingStatus;
import com.its.backend.model.Booking;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Override
    @EntityGraph(attributePaths = {"center", "client"})
    List<Booking> findAll();

    @EntityGraph(attributePaths = {"center", "client"})
    List<Booking> findByClient_IdOrderByCreatedAtDesc(UUID clientId);

    @EntityGraph(attributePaths = {"center", "client"})
    List<Booking> findByCenter_IdOrderByCreatedAtDesc(UUID centerId);

    @EntityGraph(attributePaths = {"center", "client"})
    List<Booking> findByCenter_Owner_IdOrderByCreatedAtDesc(UUID ownerId);

    boolean existsByCenter_Id(UUID centerId);

    boolean existsByClient_IdAndCenter_Owner_Id(UUID clientId, UUID ownerId);

    boolean existsByClient_IdAndCenter_IdAndStatusIn(UUID clientId, UUID centerId, Collection<BookingStatus> statuses);

    // ---------- availability (Phase 2) ----------
    // A booking BLOCKS its dates when it is CONFIRMED, or PENDING with a hold that has not expired yet.
    // Dates are half-open [start, end): a booking ending on the 1st does not clash with one starting on the 1st.

    String BLOCKING = "(b.status = com.its.backend.enums.BookingStatus.CONFIRMED or "
            + "(b.status = com.its.backend.enums.BookingStatus.PENDING and b.holdExpiresAt > :now))";

    /** Is any other blocking booking overlapping [start, end) for this center? excludeId = booking to ignore. */
    @Query("select count(b) > 0 from Booking b where b.center.id = :centerId and b.id <> :excludeId "
            + "and b.startDate < :end and b.endDate > :start and " + BLOCKING)
    boolean existsOverlap(@Param("centerId") UUID centerId, @Param("start") LocalDate start,
                          @Param("end") LocalDate end, @Param("now") LocalDateTime now,
                          @Param("excludeId") UUID excludeId);

    /** Blocking bookings that have not ended before 'from', soonest first (used to show unavailable dates). */
    @Query("select b from Booking b where b.center.id = :centerId and b.endDate > :from and " + BLOCKING
            + " order by b.startDate")
    List<Booking> findBlocking(@Param("centerId") UUID centerId, @Param("from") LocalDate from,
                               @Param("now") LocalDateTime now);

    /** Is a confirmed booking running on 'today' for this center? */
    boolean existsByCenter_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
            UUID centerId, BookingStatus status, LocalDate today, LocalDate today2);

    // ---------- scheduled maintenance ----------

    @EntityGraph(attributePaths = {"center", "client", "request"})
    List<Booking> findByStatusAndHoldExpiresAtBefore(BookingStatus status, LocalDateTime time);

    @EntityGraph(attributePaths = {"center", "client"})
    List<Booking> findByStatusAndEndDateLessThanEqual(BookingStatus status, LocalDate date);

    @EntityGraph(attributePaths = {"center"})
    List<Booking> findByStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
            BookingStatus status, LocalDate today, LocalDate today2);

    /** Atomic "expire only if still pending and really overdue" (safe against a concurrent payment). */
    @Modifying(flushAutomatically = true)
    @Query("update Booking b set b.status = com.its.backend.enums.BookingStatus.EXPIRED, b.updatedAt = :now "
            + "where b.id = :id and b.status = com.its.backend.enums.BookingStatus.PENDING and b.holdExpiresAt < :now")
    int expireIfStillPending(@Param("id") UUID id, @Param("now") LocalDateTime now);

    @EntityGraph(attributePaths = {"center", "client", "request"})
    Optional<Booking> findFirstByRequest_IdAndStatusOrderByCreatedAtDesc(UUID requestId, BookingStatus status);
}
