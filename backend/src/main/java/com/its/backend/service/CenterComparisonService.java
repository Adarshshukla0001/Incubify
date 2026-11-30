package com.its.backend.service;

import com.its.backend.dto.CenterDto;
import com.its.backend.dto.ComparisonDto;
import com.its.backend.dto.LocalityDto;
import com.its.backend.enums.CenterStatus;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Amenity;
import com.its.backend.model.Center;
import com.its.backend.model.LocalityIntelligence;
import com.its.backend.repository.AmenityRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.LocalityIntelligenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

/**
 * Side-by-side comparison of 2-4 approved centers, using locality data that is already cached,
 * followed by a "best for you" verdict (see CenterMatchScorer).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CenterComparisonService {

    private final CenterRepository centerRepository;
    private final LocalityIntelligenceRepository localityRepository;
    private final AmenityRepository amenityRepository;

    public ComparisonDto compare(List<UUID> requestedIds) {
        return compare(requestedIds, null, null, null, null);
    }

    /**
     * @param people    team size (optional)
     * @param budget    monthly budget in rupees (optional)
     * @param minArea   minimum area in sq ft (optional; defaults to people x 10)
     * @param amenityIds facilities the client needs (optional)
     */
    public ComparisonDto compare(List<UUID> requestedIds, Integer people, BigDecimal budget, Double minArea,
                                 List<UUID> amenityIds) {
        List<UUID> ids = new ArrayList<>(new LinkedHashSet<>(requestedIds == null ? List.<UUID>of() : requestedIds));
        if (ids.size() < 2 || ids.size() > 4) {
            throw new BadRequestException("Choose between 2 and 4 different centers to compare");
        }
        if (people != null && (people < 1 || people > 1000)) {
            throw new BadRequestException("people must be between 1 and 1000");
        }
        if (budget != null && budget.signum() < 0) {
            throw new BadRequestException("budget cannot be negative");
        }

        Map<UUID, Center> byId = new LinkedHashMap<>();
        for (Center c : centerRepository.findAllById(ids)) {
            if (c.getStatus() == CenterStatus.APPROVED) {
                byId.put(c.getId(), c);
            }
        }
        for (UUID id : ids) {
            if (!byId.containsKey(id)) {
                throw new ResourceNotFoundException("Center not found: " + id);
            }
        }
        Map<UUID, LocalityIntelligence> locality = new LinkedHashMap<>();
        for (LocalityIntelligence l : localityRepository.findByCenter_IdIn(ids)) {
            locality.put(l.getCenter().getId(), l);
        }

        List<ComparisonDto.Entry> entries = new ArrayList<>();
        List<CenterMatchScorer.Candidate> candidates = new ArrayList<>();
        for (UUID id : ids) {                                   // keep the order the user chose
            Center c = byId.get(id);
            LocalityIntelligence l = locality.get(id);
            entries.add(new ComparisonDto.Entry(CenterDto.from(c, false), pricePerSeat(c),
                    l == null ? null : l.getConnectivityScore(),
                    l == null ? null : l.getInfrastructureScore(),
                    l == null ? null : l.getOverallScore(),
                    l == null ? Map.of() : LocalityDto.from(l, "OK").nearest()));
            candidates.add(new CenterMatchScorer.Candidate(c, l == null ? null : l.getOverallScore()));
        }

        CenterMatchScorer.Requirement requirement = requirement(people, budget, minArea, amenityIds);
        return new ComparisonDto(entries, highlights(entries), CenterMatchScorer.score(candidates, requirement));
    }

    private CenterMatchScorer.Requirement requirement(Integer people, BigDecimal budget, Double minArea,
                                                      List<UUID> amenityIds) {
        Set<UUID> required = amenityIds == null ? Set.of() : new LinkedHashSet<>(amenityIds);
        Map<UUID, String> names = new HashMap<>();
        if (!required.isEmpty()) {
            for (Amenity a : amenityRepository.findAllById(required)) {
                names.put(a.getId(), a.getName());
            }
        }
        return new CenterMatchScorer.Requirement(people, budget, minArea, required, names);
    }

    static Double pricePerSeat(Center c) {
        if (c.getMonthlyPrice() == null || c.getSeatingCapacity() == null || c.getSeatingCapacity() < 1) {
            return null;
        }
        return c.getMonthlyPrice().divide(BigDecimal.valueOf(c.getSeatingCapacity()), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /** The winner of each criterion; a criterion nobody has data for is left out. */
    static Map<String, UUID> highlights(List<ComparisonDto.Entry> entries) {
        Map<String, UUID> best = new LinkedHashMap<>();
        pick(best, "lowestPrice", entries, e -> e.center().monthlyPrice() == null ? null
                : e.center().monthlyPrice().doubleValue(), false);
        pick(best, "highestRating", entries, e -> e.center().totalReviews() > 0 ? e.center().rating() : null, true);
        pick(best, "largestArea", entries, e -> e.center().areaSquareFeet(), true);
        pick(best, "largestCapacity", entries, e -> e.center().seatingCapacity() == null ? null
                : e.center().seatingCapacity().doubleValue(), true);
        pick(best, "bestLocality", entries, ComparisonDto.Entry::overallScore, true);
        return best;
    }

    private static void pick(Map<String, UUID> best, String key, List<ComparisonDto.Entry> entries,
                             java.util.function.Function<ComparisonDto.Entry, Double> value, boolean higherIsBetter) {
        Comparator<ComparisonDto.Entry> byValue = Comparator.comparingDouble(
                (ToDoubleFunction<ComparisonDto.Entry>) e -> value.apply(e));
        Optional<ComparisonDto.Entry> winner = entries.stream().filter(e -> value.apply(e) != null)
                .max(higherIsBetter ? byValue : byValue.reversed());
        winner.ifPresent(e -> best.put(key, e.center().id()));
    }
}
