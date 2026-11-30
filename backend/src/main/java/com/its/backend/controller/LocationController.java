package com.its.backend.controller;

import com.its.backend.dto.LocationDto;
import com.its.backend.dto.LocationRequest;
import com.its.backend.service.LocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    /** Public. */
    @GetMapping
    public List<LocationDto> getAllLocations() {
        return locationService.getAllLocations();
    }

    /** Public. */
    @GetMapping("/search")
    public List<LocationDto> searchLocations(@RequestParam String city) {
        return locationService.searchLocationsByCity(city);
    }

    /** Public. */
    @GetMapping("/{id}")
    public LocationDto getLocationById(@PathVariable UUID id) {
        return locationService.getLocationById(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LocationDto> createLocation(@Valid @RequestBody LocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(locationService.createLocation(request));
    }
}
