package com.its.backend.controller;

import com.its.backend.dto.CenterRequestDto;
import com.its.backend.dto.SubmitCenterRequest;
import com.its.backend.security.AuthUser;
import com.its.backend.service.CenterRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class CenterRequestController {

    private final CenterRequestService service;

    // ----- client -----

    @PostMapping("/center/{centerId}")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<CenterRequestDto> createRequest(@PathVariable UUID centerId,
                                                          @AuthenticationPrincipal AuthUser me,
                                                          @Valid @RequestBody SubmitCenterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRequest(centerId, me, request));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CenterRequestDto> getMyRequests(@AuthenticationPrincipal AuthUser me) {
        return service.getMyRequests(me);
    }

    @PutMapping("/{requestId}/cancel")
    @PreAuthorize("hasRole('CLIENT')")
    public CenterRequestDto cancelRequest(@PathVariable UUID requestId, @AuthenticationPrincipal AuthUser me) {
        return service.cancelRequest(requestId, me);
    }

    // ----- partner (owner of the center) or admin -----

    @GetMapping({"/center/{centerId}", "/center/{centerId}/partner"})
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public List<CenterRequestDto> getCenterRequests(@PathVariable UUID centerId, @AuthenticationPrincipal AuthUser me) {
        return service.getCenterRequests(centerId, me);
    }

    // ----- partner -----

    @GetMapping("/partner")
    @PreAuthorize("hasRole('PARTNER')")
    public List<CenterRequestDto> getAllRequestsForPartner(@AuthenticationPrincipal AuthUser me) {
        return service.getAllRequestsForPartner(me);
    }

    @PutMapping("/{requestId}/approve")
    @PreAuthorize("hasRole('PARTNER')")
    public CenterRequestDto approveRequest(@PathVariable UUID requestId, @AuthenticationPrincipal AuthUser me) {
        return service.approveRequest(requestId, me);
    }

    @PutMapping("/{requestId}/reject")
    @PreAuthorize("hasRole('PARTNER')")
    public CenterRequestDto rejectRequest(@PathVariable UUID requestId, @AuthenticationPrincipal AuthUser me) {
        return service.rejectRequest(requestId, me);
    }
}
