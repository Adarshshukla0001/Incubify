package com.its.backend.repository;

import com.its.backend.model.LocalityIntelligence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LocalityIntelligenceRepository extends JpaRepository<LocalityIntelligence, UUID> {

    Optional<LocalityIntelligence> findByCenter_Id(UUID centerId);

    List<LocalityIntelligence> findByCenter_IdIn(Collection<UUID> centerIds);
}
