package com.its.backend.service;

import com.its.backend.dto.LocationDto;
import com.its.backend.dto.LocationRequest;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Location;
import com.its.backend.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LocationService {

    private final LocationRepository locationRepository;

    @Transactional
    public LocationDto createLocation(LocationRequest request) {
        Location location = Location.builder()
                .city(request.city().trim())
                .state(Texts.clean(request.state()))
                .country(Texts.clean(request.country()))
                .latitude(request.latitude())
                .longitude(request.longitude())
                .build();
        return LocationDto.from(locationRepository.save(location));
    }

    public List<LocationDto> getAllLocations() {
        return locationRepository.findAll().stream().map(LocationDto::from).toList();
    }

    public LocationDto getLocationById(UUID id) {
        return locationRepository.findById(id).map(LocationDto::from)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found"));
    }

    public List<LocationDto> searchLocationsByCity(String city) {
        return locationRepository.findByCityContainingIgnoreCase(city.trim()).stream()
                .map(LocationDto::from).toList();
    }
}
