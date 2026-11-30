package com.its.backend.service;

import com.its.backend.dto.CenterDto;
import com.its.backend.dto.PageResponse;
import com.its.backend.exception.BadRequestException;
import com.its.backend.model.Center;
import com.its.backend.repository.CenterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CenterSearchService {

    static final int MAX_PAGE_SIZE = 50;

    private final CenterRepository centerRepository;

    public PageResponse<CenterDto> search(CenterSearchCriteria criteria, String sort, int page, int size) {
        validate(criteria, page, size);

        Page<Center> result = centerRepository.findAll(
                CenterSpecifications.matching(criteria), PageRequest.of(page, size, toSort(sort)));
        // approved centers only reach this point, so the private fields are never included
        return PageResponse.from(result.map(c -> CenterDto.from(c, false)));
    }

    /** Only whitelisted sort keys are accepted, so nobody can sort by (or probe) arbitrary columns. */
    static Sort toSort(String sort) {
        String key = sort == null ? "relevance" : sort.trim().toLowerCase();
        Sort.Order stable = Sort.Order.asc("id");
        return switch (key) {
            case "price_asc" -> Sort.by(Sort.Order.asc("monthlyPrice").nullsLast(), stable);
            case "price_desc" -> Sort.by(Sort.Order.desc("monthlyPrice").nullsLast(), stable);
            case "rating" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("totalReviews"), stable);
            case "capacity" -> Sort.by(Sort.Order.desc("seatingCapacity").nullsLast(), stable);
            case "newest" -> Sort.by(Sort.Order.desc("createdAt"), stable);
            case "relevance" -> Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"), stable);
            default -> throw new BadRequestException(
                    "sort must be one of: relevance, price_asc, price_desc, rating, capacity, newest");
        };
    }

    private void validate(CenterSearchCriteria c, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page cannot be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (c.minPrice() != null && c.maxPrice() != null && c.minPrice().compareTo(c.maxPrice()) > 0) {
            throw new BadRequestException("minPrice cannot be greater than maxPrice");
        }
        if (c.minCapacity() != null && c.maxCapacity() != null && c.minCapacity() > c.maxCapacity()) {
            throw new BadRequestException("minCapacity cannot be greater than maxCapacity");
        }
        if (c.minRating() != null && (c.minRating() < 0 || c.minRating() > 5)) {
            throw new BadRequestException("minRating must be between 0 and 5");
        }
        if (c.startDate() != null) {
            if (c.startDate().isBefore(LocalDate.now())) {
                throw new BadRequestException("startDate cannot be in the past");
            }
            if (c.months() != null && (c.months() < 1 || c.months() > 24)) {
                throw new BadRequestException("months must be between 1 and 24");
            }
        }
        if (c.amenityIds() != null && c.amenityIds().size() > 20) {
            throw new BadRequestException("At most 20 facilities can be selected");
        }
    }
}
