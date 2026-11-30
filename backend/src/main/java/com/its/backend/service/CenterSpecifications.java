package com.its.backend.service;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the WHERE clause of the search as ONE database query (filters, facilities and date availability
 * are all evaluated by PostgreSQL, never by looping over centers in Java), so paging stays correct and fast.
 */
public final class CenterSpecifications {

    private CenterSpecifications() {
    }

    public static Specification<Center> matching(CenterSearchCriteria c) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();

            // only approved centers are ever public
            where.add(cb.equal(root.get("status"), CenterStatus.APPROVED));

            // text search over name, description and address
            if (c.q() != null && !c.q().isBlank()) {
                String pattern = likePattern(c.q());
                where.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("description")), pattern, '\\'),
                        cb.like(cb.lower(root.get("address")), pattern, '\\')));
            }
            // location = city / area / state typed by the user, matched against the address
            if (c.location() != null && !c.location().isBlank()) {
                where.add(cb.like(cb.lower(root.get("address")), likePattern(c.location()), '\\'));
            }
            if (c.minPrice() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("monthlyPrice"), c.minPrice()));
            }
            if (c.maxPrice() != null) {
                where.add(cb.lessThanOrEqualTo(root.get("monthlyPrice"), c.maxPrice()));
            }
            if (c.minCapacity() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("seatingCapacity"), c.minCapacity()));
            }
            if (c.maxCapacity() != null) {
                where.add(cb.lessThanOrEqualTo(root.get("seatingCapacity"), c.maxCapacity()));
            }
            if (c.minRating() != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("rating"), c.minRating()));
            }
            if (Boolean.TRUE.equals(c.wifi())) {
                where.add(cb.isTrue(root.get("internetWiFi")));
            }
            if (Boolean.TRUE.equals(c.meetingRooms())) {
                where.add(cb.isTrue(root.get("meetingRooms")));
            }
            if (Boolean.TRUE.equals(c.labs())) {
                where.add(cb.isTrue(root.get("labsInfrastructure")));
            }

            // facilities: the center must offer ALL selected ones
            // (counts how many of the selected facilities it has and compares with how many were asked for)
            if (c.amenityIds() != null && !c.amenityIds().isEmpty()) {
                Subquery<Long> have = query.subquery(Long.class);
                Root<Center> inner = have.from(Center.class);
                Join<Object, Object> amenity = inner.join("amenities");
                have.select(cb.count(amenity)).where(
                        cb.equal(inner.get("id"), root.get("id")),
                        amenity.get("id").in(c.amenityIds()));
                where.add(cb.equal(have, (long) c.amenityIds().size()));
            }

            if (c.startDate() != null) {
                // free for the whole stay: NOT EXISTS a blocking booking that overlaps [start, end)
                int months = c.months() == null ? 1 : c.months();
                LocalDate start = c.startDate();
                LocalDate end = start.plusMonths(months);
                Subquery<java.util.UUID> clash = query.subquery(java.util.UUID.class);
                Root<Booking> b = clash.from(Booking.class);
                clash.select(b.get("id")).where(
                        cb.equal(b.get("center").get("id"), root.get("id")),
                        cb.lessThan(b.<LocalDate>get("startDate"), end),
                        cb.greaterThan(b.<LocalDate>get("endDate"), start),
                        cb.or(
                                cb.equal(b.get("status"), BookingStatus.CONFIRMED),
                                cb.and(cb.equal(b.get("status"), BookingStatus.PENDING),
                                        cb.greaterThan(b.<LocalDateTime>get("holdExpiresAt"), LocalDateTime.now()))));
                where.add(cb.not(cb.exists(clash)));
            } else if (Boolean.TRUE.equals(c.availableOnly())) {
                where.add(cb.equal(root.get("availabilityStatus"), AvailabilityStatus.AVAILABLE));
            }

            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    /** %text% with the LIKE wildcards in the user's text neutralised (so "50%" searches for the literal text). */
    static String likePattern(String raw) {
        String escaped = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
