package com.its.backend.service;

import com.its.backend.dto.CreateReviewRequest;
import com.its.backend.dto.ReviewDto;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.exception.UnauthorizedException;
import com.its.backend.model.Center;
import com.its.backend.model.Review;
import com.its.backend.model.User;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.ReviewRepository;
import com.its.backend.repository.UserRepository;
import com.its.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final CenterRepository centerRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;

    /** The reviewer is always the logged-in client (never taken from the request body). */
    @Transactional
    public ReviewDto createReview(AuthUser me, CreateReviewRequest request) {
        User client = userRepository.findById(me.id()).orElseThrow(() -> new UnauthorizedException("Unauthorized"));
        Center center = centerRepository.findByIdForUpdate(request.centerId())
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (center.getStatus() != CenterStatus.APPROVED) {
            throw new ResourceNotFoundException("Center not found");
        }
        if (!bookingRepository.existsByClient_IdAndCenter_IdAndStatusIn(client.getId(), center.getId(),
                EnumSet.of(BookingStatus.CONFIRMED, BookingStatus.COMPLETED))) {
            throw new ForbiddenException("Only clients with a confirmed booking can review this center");
        }
        if (reviewRepository.existsByCenter_IdAndClient_Id(center.getId(), client.getId())) {
            throw new ConflictException("You have already reviewed this center");
        }

        Review review = Review.builder()
                .center(center)
                .client(client)
                .rating(request.rating())
                .comment(Texts.clean(request.comment()))
                .build();
        Review saved = reviewRepository.saveAndFlush(review);

        // keep the center's average rating and review count in sync
        Double average = reviewRepository.averageRatingForCenter(center.getId());
        center.setRating(average == null ? 0.0
                : BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).doubleValue());
        center.setTotalReviews((int) reviewRepository.countByCenter_Id(center.getId()));
        centerRepository.save(center);

        return ReviewDto.from(saved);
    }

    public List<ReviewDto> getAllReviews() {
        return reviewRepository.findAll().stream().map(ReviewDto::from).toList();
    }

    public ReviewDto getReviewById(UUID id) {
        return ReviewDto.from(reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found")));
    }

    /** Public: only reviews of approved centers are visible. */
    public List<ReviewDto> getReviewsByCenter(UUID centerId) {
        Center center = centerRepository.findById(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (center.getStatus() != CenterStatus.APPROVED) {
            throw new ResourceNotFoundException("Center not found");
        }
        return reviewRepository.findByCenter_IdOrderByCreatedAtDesc(centerId).stream()
                .map(ReviewDto::from).toList();
    }

    public List<ReviewDto> getReviewsByClient(UUID clientId, AuthUser me) {
        if (!me.isAdmin() && !me.id().equals(clientId)) {
            throw new ForbiddenException("You can only view your own reviews");
        }
        return reviewRepository.findByClient_IdOrderByCreatedAtDesc(clientId).stream()
                .map(ReviewDto::from).toList();
    }
}
