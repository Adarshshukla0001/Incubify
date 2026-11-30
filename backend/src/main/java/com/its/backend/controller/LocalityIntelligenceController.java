package com.its.backend.controller;

import com.its.backend.dto.LocalityDto;
import com.its.backend.security.AuthUser;
import com.its.backend.service.LocalityIntelligenceService;
import com.its.backend.service.MapServiceHealth;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/locality-intelligence")
@RequiredArgsConstructor
public class LocalityIntelligenceController {

    private final LocalityIntelligenceService localityService;
    private final MapServiceHealth mapServiceHealth;

    /** Public for approved centers: nearby places + scores (cached; loaded from OpenStreetMap on first use). */
    @GetMapping("/center/{centerId}")
    public LocalityDto getByCenter(@PathVariable UUID centerId) {
        return localityService.getForCenter(centerId);
    }

    /** Admin or the owner: fetch fresh data from OpenStreetMap now. */
    @PostMapping("/center/{centerId}/refresh")
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public LocalityDto refresh(@PathVariable UUID centerId, @AuthenticationPrincipal AuthUser me) {
        return localityService.refresh(centerId, me);
    }

    /** Partner/admin: which map services can this server reach right now (and how fast)? */
    @GetMapping("/diagnose")
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public List<MapServiceHealth.Status> diagnose() {
        return mapServiceHealth.check();
    }
}
