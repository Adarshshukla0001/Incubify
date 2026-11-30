package com.its.backend.repository;

import com.its.backend.model.Review;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    @Override
    @EntityGraph(attributePaths = {"center", "client"})
    List<Review> findAll();

    @EntityGraph(attributePaths = {"center", "client"})
    List<Review> findByCenter_IdOrderByCreatedAtDesc(UUID centerId);

    @EntityGraph(attributePaths = {"center", "client"})
    List<Review> findByClient_IdOrderByCreatedAtDesc(UUID clientId);

    boolean existsByCenter_IdAndClient_Id(UUID centerId, UUID clientId);

    long countByCenter_Id(UUID centerId);

    /** null when the center has no reviews yet. */
    @Query("select avg(r.rating) from Review r where r.center.id = :centerId")
    Double averageRatingForCenter(@Param("centerId") UUID centerId);
}
