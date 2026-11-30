package com.its.backend.repository;

import com.its.backend.model.Amenity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AmenityRepository extends JpaRepository<Amenity, UUID> {

    boolean existsByNameIgnoreCase(String name);
}
