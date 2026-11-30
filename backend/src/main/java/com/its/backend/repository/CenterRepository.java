package com.its.backend.repository;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.model.Center;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CenterRepository extends JpaRepository<Center, UUID>, JpaSpecificationExecutor<Center> {

    // @EntityGraph loads the owner in the same query (avoids one extra query per center)
    @Override
    @EntityGraph(attributePaths = "owner")
    List<Center> findAll();

    @Override
    @EntityGraph(attributePaths = "owner")
    Optional<Center> findById(UUID id);

    /** Filtered + paged search; the owner is loaded in the same query (no extra query per row). */
    @Override
    @EntityGraph(attributePaths = "owner")
    Page<Center> findAll(Specification<Center> spec, Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    List<Center> findByOwner_IdOrderByCreatedAtDesc(UUID ownerId);

    @EntityGraph(attributePaths = "owner")
    List<Center> findByStatusOrderByCreatedAtDesc(CenterStatus status);

    @EntityGraph(attributePaths = "owner")
    List<Center> findByStatusAndAvailabilityStatusOrderByCreatedAtDesc(CenterStatus status,
                                                                       AvailabilityStatus availabilityStatus);

    /** Row lock (SELECT ... FOR UPDATE): two people cannot confirm the same center at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Center c where c.id = :id")
    Optional<Center> findByIdForUpdate(@Param("id") UUID id);
}
