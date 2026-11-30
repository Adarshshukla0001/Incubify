package com.its.backend.service;

import com.its.backend.dto.ComparisonDto;
import com.its.backend.model.Amenity;
import com.its.backend.model.Center;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * "How good is this center for YOU?" as a percentage (100 % = perfect on every criterion).
 * Plain, explainable rules; no learning involved, so it is also the safe fallback for the ML service in Phase 4.
 *
 *   Price ............ 20 points   within the budget (or the cheapest of the compared centers) = full points
 *   Space ............ 20 points   seats and area against the team (or against the other centers)
 *   Facilities ....... 20 points   share of the required facilities the center has (or relative count)
 *   Neighbourhood .... 25 points   overall locality score / 10
 *   Rating ........... 15 points   average rating / 5 (no reviews yet = neutral half points)
 * Missing information gives HALF points, never zero and never full, so unknowns do not decide the winner.
 */
public final class CenterMatchScorer {

    static final int W_PRICE = 20;
    static final int W_SPACE = 20;
    static final int W_FACILITIES = 20;
    static final int W_LOCATION = 25;
    static final int W_RATING = 15;
    static final int SQFT_PER_PERSON = 10;

    private CenterMatchScorer() {
    }

    /** What the client needs. Every field is optional; an empty requirement means "compare them with each other". */
    public record Requirement(Integer people, BigDecimal monthlyBudget, Double minAreaSqFt,
                              Set<UUID> requiredAmenityIds, Map<UUID, String> amenityNames) {

        public static Requirement none() {
            return new Requirement(null, null, null, Set.of(), Map.of());
        }

        public boolean isGiven() {
            return (people != null && people > 0)
                    || (monthlyBudget != null && monthlyBudget.signum() > 0)
                    || (minAreaSqFt != null && minAreaSqFt > 0)
                    || (requiredAmenityIds != null && !requiredAmenityIds.isEmpty());
        }

        double neededArea() {
            if (minAreaSqFt != null && minAreaSqFt > 0) {
                return minAreaSqFt;
            }
            return people != null && people > 0 ? people * (double) SQFT_PER_PERSON : 0;
        }
    }

    /** A center together with its overall neighbourhood score (null when not loaded). */
    public record Candidate(Center center, Double localityOverall) {
    }

    public static ComparisonDto.Verdict score(List<Candidate> candidates, Requirement requirement) {
        Requirement req = requirement == null ? Requirement.none() : requirement;
        BigDecimal cheapest = null;
        for (Candidate candidate : candidates) {
            BigDecimal p = candidate.center().getMonthlyPrice();
            if (p != null && p.signum() > 0 && (cheapest == null || p.compareTo(cheapest) < 0)) {
                cheapest = p;
            }
        }
        double maxCapacity = candidates.stream().map(c -> c.center().getSeatingCapacity())
                .filter(v -> v != null).mapToInt(Integer::intValue).max().orElse(0);
        double maxArea = candidates.stream().map(c -> c.center().getAreaSquareFeet())
                .filter(v -> v != null).mapToDouble(Double::doubleValue).max().orElse(0);
        int maxFacilities = candidates.stream().mapToInt(c -> c.center().getAmenities().size()).max().orElse(0);
        boolean several = candidates.size() > 1;

        List<ComparisonDto.CenterVerdict> ranking = new ArrayList<>();
        for (Candidate c : candidates) {
            List<String> strengths = new ArrayList<>();
            List<String> gaps = new ArrayList<>();
            List<ComparisonDto.Criterion> criteria = List.of(
                    price(c.center(), req, cheapest, several, strengths, gaps),
                    space(c.center(), req, maxCapacity, maxArea, strengths, gaps),
                    facilities(c.center(), req, maxFacilities, strengths, gaps),
                    location(c.localityOverall(), strengths, gaps),
                    rating(c.center(), strengths, gaps));
            double total = criteria.stream().mapToDouble(ComparisonDto.Criterion::points).sum();
            int percent = (int) Math.max(0, Math.min(100, Math.round(total)));
            ranking.add(new ComparisonDto.CenterVerdict(c.center().getId(), c.center().getName(), percent,
                    label(percent), criteria, strengths, gaps));
        }

        Map<UUID, Candidate> byId = candidates.stream()
                .collect(Collectors.toMap(c -> c.center().getId(), c -> c, (a, b) -> a));
        ranking.sort(Comparator
                .comparingInt(ComparisonDto.CenterVerdict::scorePercent).reversed()
                .thenComparing((ComparisonDto.CenterVerdict v) -> {
                    Double locality = byId.get(v.centerId()).localityOverall();
                    return locality == null ? -1.0 : locality;
                }, Comparator.reverseOrder())
                .thenComparing((ComparisonDto.CenterVerdict v) -> {
                    BigDecimal price = byId.get(v.centerId()).center().getMonthlyPrice();
                    return price == null ? BigDecimal.valueOf(Long.MAX_VALUE) : price;
                }));

        ComparisonDto.CenterVerdict top = ranking.get(0);
        return new ComparisonDto.Verdict(top.centerId(), summary(top, req.isGiven()), req.isGiven(), ranking);
    }

    // ---------- criteria ----------

    private static ComparisonDto.Criterion price(Center c, Requirement req, BigDecimal cheapest, boolean several,
                                                 List<String> strengths, List<String> gaps) {
        BigDecimal price = c.getMonthlyPrice();
        if (price == null || price.signum() <= 0) {
            return criterion("price", "Price", W_PRICE, W_PRICE / 2.0, "Price is not listed");
        }
        BigDecimal budget = req.monthlyBudget();
        if (budget != null && budget.signum() > 0) {
            if (price.compareTo(budget) <= 0) {
                strengths.add("Within your budget (" + rupees(price) + " of " + rupees(budget) + " per month)");
                return criterion("price", "Price", W_PRICE, W_PRICE, "Within budget: " + rupees(price));
            }
            double ratio = price.divide(budget, 4, RoundingMode.HALF_UP).doubleValue();
            double fraction = Math.max(0, 1 - (ratio - 1));      // 100 % over budget = 0 points
            gaps.add(rupees(price.subtract(budget)) + " over your budget");
            return criterion("price", "Price", W_PRICE, W_PRICE * fraction, rupees(price) + " is above the budget");
        }
        if (cheapest == null) {
            return criterion("price", "Price", W_PRICE, W_PRICE / 2.0, "No prices to compare");
        }
        double fraction = cheapest.divide(price, 4, RoundingMode.HALF_UP).doubleValue();
        if (several && price.compareTo(cheapest) == 0) {
            strengths.add("Lowest price of the compared centers (" + rupees(price) + ")");
        }
        return criterion("price", "Price", W_PRICE, W_PRICE * fraction, rupees(price) + " per month");
    }

    private static ComparisonDto.Criterion space(Center c, Requirement req, double maxCapacity, double maxArea,
                                                 List<String> strengths, List<String> gaps) {
        List<Double> parts = new ArrayList<>();
        List<String> notes = new ArrayList<>();

        Integer seats = c.getSeatingCapacity();
        if (seats == null) {
            parts.add(0.5);
            notes.add("seats not listed");
        } else if (req.people() != null && req.people() > 0) {
            parts.add(Math.min(1.0, seats / (double) req.people()));
            if (seats >= req.people()) {
                strengths.add(seats + " seats for your team of " + req.people());
            } else {
                gaps.add("Only " + seats + " seats for your team of " + req.people());
            }
            notes.add(seats + " seats");
        } else {
            parts.add(maxCapacity > 0 ? seats / maxCapacity : 0.5);
            notes.add(seats + " seats");
        }

        Double area = c.getAreaSquareFeet();
        double neededArea = req.neededArea();
        if (area == null) {
            parts.add(0.5);
            notes.add("area not listed");
        } else if (neededArea > 0) {
            parts.add(Math.min(1.0, area / neededArea));
            if (area >= neededArea) {
                strengths.add(Math.round(area) + " sq ft covers the " + Math.round(neededArea) + " sq ft you need");
            } else {
                gaps.add(Math.round(neededArea - area) + " sq ft short of the " + Math.round(neededArea) + " sq ft you need");
            }
            notes.add(Math.round(area) + " sq ft");
        } else {
            parts.add(maxArea > 0 ? area / maxArea : 0.5);
            notes.add(Math.round(area) + " sq ft");
        }
        double fraction = parts.stream().mapToDouble(Double::doubleValue).average().orElse(0.5);
        return criterion("space", "Space & capacity", W_SPACE, W_SPACE * fraction, String.join(", ", notes));
    }

    private static ComparisonDto.Criterion facilities(Center c, Requirement req, int maxFacilities,
                                                      List<String> strengths, List<String> gaps) {
        Set<UUID> have = c.getAmenities().stream().map(Amenity::getId).collect(Collectors.toSet());
        Set<UUID> required = req.requiredAmenityIds() == null ? Set.of() : req.requiredAmenityIds();
        if (!required.isEmpty()) {
            List<UUID> missing = required.stream().filter(id -> !have.contains(id)).toList();
            int matched = required.size() - missing.size();
            if (missing.isEmpty()) {
                strengths.add("Has all " + required.size() + " facilities you need");
            } else {
                String names = missing.stream().map(id -> req.amenityNames().getOrDefault(id, "a required facility"))
                        .collect(Collectors.joining(", "));
                gaps.add("Missing: " + names);
            }
            return criterion("facilities", "Facilities", W_FACILITIES, W_FACILITIES * matched / (double) required.size(),
                    matched + " of " + required.size() + " required facilities");
        }
        if (maxFacilities == 0) {
            return criterion("facilities", "Facilities", W_FACILITIES, W_FACILITIES / 2.0, "No facilities listed");
        }
        int count = have.size();
        if (count == maxFacilities && count > 0) {
            strengths.add("Most facilities of the compared centers (" + count + ")");
        }
        return criterion("facilities", "Facilities", W_FACILITIES, W_FACILITIES * count / (double) maxFacilities,
                count + " facilities");
    }

    private static ComparisonDto.Criterion location(Double overall, List<String> strengths, List<String> gaps) {
        if (overall == null) {
            return criterion("location", "Neighbourhood", W_LOCATION, W_LOCATION / 2.0, "Neighbourhood data not available");
        }
        if (overall >= 7) {
            strengths.add("Strong neighbourhood (" + one(overall) + "/10)");
        } else if (overall < 4) {
            gaps.add("Weak neighbourhood (" + one(overall) + "/10)");
        }
        return criterion("location", "Neighbourhood", W_LOCATION, W_LOCATION * Math.max(0, Math.min(10, overall)) / 10.0,
                one(overall) + " / 10");
    }

    private static ComparisonDto.Criterion rating(Center c, List<String> strengths, List<String> gaps) {
        if (c.getTotalReviews() <= 0) {
            return criterion("rating", "Rating", W_RATING, W_RATING / 2.0, "No reviews yet");
        }
        if (c.getRating() >= 4.0) {
            strengths.add("Rated " + one(c.getRating()) + "/5 by " + c.getTotalReviews() + " clients");
        } else if (c.getRating() < 3.0) {
            gaps.add("Low rating (" + one(c.getRating()) + "/5)");
        }
        return criterion("rating", "Rating", W_RATING, W_RATING * Math.max(0, Math.min(5, c.getRating())) / 5.0,
                one(c.getRating()) + " / 5 from " + c.getTotalReviews() + " reviews");
    }

    // ---------- helpers ----------

    private static ComparisonDto.Criterion criterion(String key, String label, int weight, double points, String note) {
        return new ComparisonDto.Criterion(key, label, weight, Math.round(points * 10) / 10.0, note);
    }

    static String label(int percent) {
        if (percent >= 85) {
            return "Excellent match";
        }
        if (percent >= 70) {
            return "Good match";
        }
        if (percent >= 50) {
            return "Fair match";
        }
        return "Weak match";
    }

    private static String summary(ComparisonDto.CenterVerdict top, boolean requirementBased) {
        StringBuilder text = new StringBuilder(top.centerName())
                .append(requirementBased ? " is the closest match to your requirement (" : " is the best overall choice among the centers you compared (")
                .append(top.scorePercent()).append("%).");
        top.strengths().stream().limit(2).forEach(s -> text.append(' ').append(s).append('.'));
        if (top.scorePercent() < 50) {
            text.append(" None of these centers matches strongly; consider widening your search.");
        }
        return text.toString();
    }

    private static String rupees(BigDecimal amount) {
        return "\u20b9" + String.format(java.util.Locale.ENGLISH, "%,d", amount.setScale(0, RoundingMode.HALF_UP).longValue());
    }

    private static String one(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
