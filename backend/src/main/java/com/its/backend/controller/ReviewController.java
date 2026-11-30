package com.its.backend.controller;

import com.its.backend.dto.CreateReviewRequest;
import com.its.backend.dto.ReviewDto;
import com.its.backend.security.AuthUser;
import com.its.backend.service.ReviewService;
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
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ReviewDto> createReview(@AuthenticationPrincipal AuthUser me,
                                                  @Valid @RequestBody CreateReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.createReview(me, request));
    }

    /** Public. */
    @GetMapping("/center/{centerId}")
    public List<ReviewDto> getReviewsByCenter(@PathVariable UUID centerId) {
        return reviewService.getReviewsByCenter(centerId);
    }

    @GetMapping("/client/{clientId}")
    @PreAuthorize("hasAnyRole('CLIENT','ADMIN')")
    public List<ReviewDto> getReviewsByClient(@PathVariable UUID clientId, @AuthenticationPrincipal AuthUser me) {
        return reviewService.getReviewsByClient(clientId, me);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<ReviewDto> getAllReviews() {
        return reviewService.getAllReviews();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ReviewDto getReviewById(@PathVariable UUID id) {
        return reviewService.getReviewById(id);
    }
}
