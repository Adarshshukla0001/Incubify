package com.its.backend.controller;

import com.its.backend.dto.AdminCenterUpdateRequest;
import com.its.backend.dto.AvailabilityDto;
import com.its.backend.dto.CenterDto;
import com.its.backend.dto.ComparisonDto;
import com.its.backend.dto.PageResponse;
import com.its.backend.dto.CenterUpsertRequest;
import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.security.AuthUser;
import com.its.backend.service.AvailabilityService;
import com.its.backend.service.CenterComparisonService;
import com.its.backend.service.CenterSearchCriteria;
import com.its.backend.service.CenterSearchService;
import com.its.backend.service.CenterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/centers")
@RequiredArgsConstructor
public class CenterController {

    private final CenterService centerService;
    private final AvailabilityService availabilityService;
    private final CenterSearchService searchService;
    private final CenterComparisonService comparisonService;

    // ----- public -----

    @GetMapping("/approved")
    public List<CenterDto> getApprovedAvailableCenters() {
        return centerService.getApprovedAvailableCenters();
    }

    /**
     * Public search with filters, sorting and paging, all done by the database.
     * Example: /api/centers/search?location=pune&minPrice=5000&maxPrice=20000&minCapacity=10&minRating=4
     *          &amenityIds=<uuid>&amenityIds=<uuid>&startDate=2026-12-01&months=3&sort=price_asc&page=0&size=12
     */
    @GetMapping("/search")
    public PageResponse<CenterDto> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minCapacity,
            @RequestParam(required = false) Integer maxCapacity,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Boolean wifi,
            @RequestParam(required = false) Boolean meetingRooms,
            @RequestParam(required = false) Boolean labs,
            @RequestParam(required = false) List<UUID> amenityIds,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) Integer months,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        CenterSearchCriteria criteria = new CenterSearchCriteria(q, location, minPrice, maxPrice, minCapacity,
                maxCapacity, minRating, wifi, meetingRooms, labs, amenityIds, availableOnly, startDate, months);
        return searchService.search(criteria, sort, page, size);
    }

    /**
     * Public: compare 2-4 centers, e.g. /api/centers/compare?ids=<uuid>,<uuid>,<uuid>
     * Optional requirement for the "best for you" verdict: people, budget (rupees per month), minArea (sq ft),
     * amenityIds (facilities the client needs).
     */
    @GetMapping("/compare")
    public ComparisonDto compare(@RequestParam List<UUID> ids,
                                 @RequestParam(required = false) Integer people,
                                 @RequestParam(required = false) BigDecimal budget,
                                 @RequestParam(required = false) Double minArea,
                                 @RequestParam(required = false) List<UUID> amenityIds) {
        return comparisonService.compare(ids, people, budget, minArea, amenityIds);
    }

    /** Public for approved centers; the owner and admins can also open their non-approved ones. */
    @GetMapping("/{id}")
    public CenterDto getById(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return centerService.getById(id, me);
    }

    /** Public: which dates are already reserved, and from when could the same stay start? */
    @GetMapping("/{id}/availability")
    public AvailabilityDto getAvailability(
            @PathVariable UUID id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(defaultValue = "1") int months) {
        return availabilityService.getAvailability(id, startDate, months);
    }

    // ----- partner -----

    @PostMapping
    @PreAuthorize("hasRole('PARTNER')")
    public ResponseEntity<CenterDto> createCenter(@AuthenticationPrincipal AuthUser me,
                                                  @Valid @RequestBody CenterUpsertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(centerService.createCenter(me, request));
    }

    @GetMapping("/partner")
    @PreAuthorize("hasRole('PARTNER')")
    public List<CenterDto> getPartnerCenters(@AuthenticationPrincipal AuthUser me) {
        return centerService.getPartnerCenters(me);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('PARTNER')")
    public CenterDto updateCenter(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me,
                                  @Valid @RequestBody CenterUpsertRequest request) {
        return centerService.updateCenter(id, me, request);
    }

    // ----- partner (owner) or admin -----

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public ResponseEntity<Void> deleteCenter(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        centerService.deleteCenter(id, me);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/availability/{availabilityStatus}")
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public CenterDto updateAvailability(@PathVariable UUID id, @PathVariable AvailabilityStatus availabilityStatus,
                                        @AuthenticationPrincipal AuthUser me) {
        return centerService.updateAvailability(id, availabilityStatus, me);
    }

    // ----- admin only -----

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<CenterDto> getAllCenters(@AuthenticationPrincipal AuthUser me) {
        return centerService.getAllCenters(me);
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CenterDto> getPendingCenters(@AuthenticationPrincipal AuthUser me) {
        return centerService.getPendingCenters(me);
    }

    @PutMapping("/{id}/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public CenterDto updateCenterByAdmin(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me,
                                         @Valid @RequestBody AdminCenterUpdateRequest request) {
        return centerService.updateCenterByAdmin(id, request, me);
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public CenterDto approveCenter(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return centerService.updateStatus(id, CenterStatus.APPROVED, me);
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public CenterDto rejectCenter(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return centerService.updateStatus(id, CenterStatus.REJECTED, me);
    }

    @PutMapping("/{id}/status/{status}")
    @PreAuthorize("hasRole('ADMIN')")
    public CenterDto updateStatus(@PathVariable UUID id, @PathVariable CenterStatus status,
                                  @AuthenticationPrincipal AuthUser me) {
        return centerService.updateStatus(id, status, me);
    }
}
