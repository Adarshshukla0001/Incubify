package com.its.backend.controller;

import com.its.backend.dto.GeocodeResult;
import com.its.backend.service.GeocodingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Address lookup for the "add center" form. Only logged-in partners/admins (it calls an outside service). */
@RestController
@RequestMapping("/api/geocode")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
public class GeocodeController {

    private final GeocodingService geocodingService;

    /** Click on the map -> address with PIN code. */
    @GetMapping("/reverse")
    public GeocodeResult reverse(@RequestParam double lat, @RequestParam double lon) {
        return geocodingService.reverse(lat, lon);
    }

    /** Typed address -> positions on the map. */
    @GetMapping("/search")
    public List<GeocodeResult> search(@RequestParam String q) {
        return geocodingService.search(q);
    }
}
