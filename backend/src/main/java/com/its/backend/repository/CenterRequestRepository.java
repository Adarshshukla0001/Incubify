package com.its.backend.repository;

import com.its.backend.enums.RequestStatus;
import com.its.backend.model.CenterRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CenterRequestRepository extends JpaRepository<CenterRequest, UUID> {

    @EntityGraph(attributePaths = {"center", "client"})
    List<CenterRequest> findByClient_IdOrderByCreatedAtDesc(UUID clientId);

    @EntityGraph(attributePaths = {"center", "client"})
    List<CenterRequest> findByCenter_IdOrderByCreatedAtDesc(UUID centerId);

    @EntityGraph(attributePaths = {"center", "client"})
    List<CenterRequest> findByCenter_Owner_IdOrderByCreatedAtDesc(UUID ownerId);

    boolean existsByClient_IdAndCenter_IdAndStatusIn(UUID clientId, UUID centerId, Collection<RequestStatus> statuses);

    /** Did this client apply to any center owned by this partner? (lets a partner see the client's contact info) */
    boolean existsByClient_IdAndCenter_Owner_Id(UUID clientId, UUID ownerId);
}
