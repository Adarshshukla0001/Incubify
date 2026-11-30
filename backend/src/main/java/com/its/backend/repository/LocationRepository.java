package com.its.backend.repository;

import com.its.backend.model.Location;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LocationRepository extends JpaRepository<Location, UUID> {

    List<Location> findByCityContainingIgnoreCase(String city);
}
