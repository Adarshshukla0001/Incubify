package com.its.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.its.backend.enums.PlaceCategory;
import com.its.backend.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds the NEAREST place of every important kind around a point, using the free OpenStreetMap Overpass API.
 *
 * Widening-ring search: first everything within 1 km is requested; only the kinds still missing are asked again
 * within 3 km, then 10 km, 30 km, 100 km and finally 250 km. So a hospital 40 km away is still found, while a
 * dense city is answered by the very first (small, fast) request.
 * Several mirror servers can be configured and are tried in order.
 */
@Component
public class OverpassClient {

    private static final Logger log = LoggerFactory.getLogger(OverpassClient.class);
    private static final String USER_AGENT = "Incubify-Capstone/1.0 (student project)";

    /** The search rings in metres. */
    static final int[] RINGS = {1_000, 3_000, 10_000, 30_000, 100_000, 250_000};

    /** A place found on the map, before it is saved. */
    public record RawPlace(PlaceCategory category, String name, double latitude, double longitude, int distanceMeters) {
    }

    /** Places plus an optional warning (set when only part of the search could be completed). */
    public record FetchResult(List<RawPlace> places, String warning) {
    }

    private final ObjectMapper mapper;
    private final List<String> endpoints;
    private final Duration requestTimeout;
    private final long maxTotalMillis;
    private final HttpClient http;

    public OverpassClient(ObjectMapper mapper,
                          @Value("${locality.overpass-urls}") String urls,
                          @Value("${locality.timeout-seconds:30}") int timeoutSeconds,
                          @Value("${locality.max-total-seconds:100}") int maxTotalSeconds) {
        this.mapper = mapper;
        this.endpoints = Arrays.stream(urls.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        this.requestTimeout = Duration.ofSeconds(timeoutSeconds);
        this.maxTotalMillis = maxTotalSeconds * 1000L;
        // HTTP/1.1 avoids rare HTTP/2 problems with some proxies and public servers
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(8)).build();
    }

    /**
     * Widening search for the given kinds only.
     * @param wanted    the kinds still needed (the caller may already have the others from another source)
     * @param maxMillis give up widening after this long and return what was found, with a warning
     * @throws ExternalServiceException when not even the first ring could be loaded from any server
     */
    public FetchResult fetchNearby(double lat, double lon, Set<PlaceCategory> wanted, long maxMillis) {
        Set<PlaceCategory> missing = EnumSet.noneOf(PlaceCategory.class);
        missing.addAll(wanted);
        Map<PlaceCategory, Integer> searchedUpTo = new EnumMap<>(PlaceCategory.class);
        List<RawPlace> all = new ArrayList<>();
        String warning = null;
        boolean anyRequestWorked = false;
        long started = System.currentTimeMillis();

        for (int ring : RINGS) {
            Map<PlaceCategory, Integer> radii = radiiFor(missing, ring, searchedUpTo);
            if (radii.isEmpty()) {
                break;                                           // everything found (or searched as far as allowed)
            }
            if (System.currentTimeMillis() - started > maxMillis) {
                warning = "The search for far-away places was stopped to save time; open it again later to finish.";
                break;
            }
            try {
                List<RawPlace> found = run(buildQuery(lat, lon, radii), lat, lon, radii);
                anyRequestWorked = true;
                all.addAll(found);
                radii.forEach(searchedUpTo::put);
                found.forEach(p -> missing.remove(p.category()));
            } catch (ExternalServiceException e) {
                if (!anyRequestWorked) {
                    throw e;
                }
                log.warn("Wider search ring {} m failed: {}", ring, e.getMessage());
                warning = "Some far-away places could not be searched this time and will be retried soon.";
                break;
            }
            pause(400);                                          // be polite to the free public server
        }
        return new FetchResult(nearestPerCategory(all), warning);
    }

    /** Same, for every kind and the default time limit. */
    public FetchResult fetchNearby(double lat, double lon) {
        return fetchNearby(lat, lon, EnumSet.allOf(PlaceCategory.class), maxTotalMillis);
    }

    /** For each still-missing category: the radius to search in this ring (never beyond its own maximum). */
    static Map<PlaceCategory, Integer> radiiFor(Set<PlaceCategory> missing, int ring, Map<PlaceCategory, Integer> searchedUpTo) {
        Map<PlaceCategory, Integer> radii = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : missing) {
            int radius = Math.min(ring, c.getMaxSearchMeters());
            if (radius > searchedUpTo.getOrDefault(c, 0)) {      // skip kinds already searched this far
                radii.put(c, radius);
            }
        }
        return radii;
    }

    /** Every category searched within the same radius (used by tests). */
    static Map<PlaceCategory, Integer> allWithin(int meters) {
        Map<PlaceCategory, Integer> radii = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : PlaceCategory.values()) {
            radii.put(c, meters);
        }
        return radii;
    }

    /** Sends one query to the configured servers (in order) and returns the parsed places. */
    private List<RawPlace> run(String query, double lat, double lon, Map<PlaceCategory, Integer> radii) {
        String form = "data=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        List<String> problems = new ArrayList<>();

        for (String endpoint : endpoints) {
            String host = URI.create(endpoint).getHost();
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(requestTimeout)
                        .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                        .header("Accept", "application/json")
                        .header("User-Agent", USER_AGENT)
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    return parse(response.body(), lat, lon, radii);
                }
                problems.add(host + ": HTTP " + response.statusCode());
                if (response.statusCode() == 429 || response.statusCode() >= 500) {
                    pause(1200);                                  // server is busy: give it a moment before the next mirror
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ExternalServiceException("Map request was interrupted");
            } catch (ExternalServiceException e) {
                problems.add(host + ": " + e.getMessage());
            } catch (IOException | RuntimeException e) {
                problems.add(host + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            }
        }
        String summary = problems.isEmpty() ? "no map server is configured" : String.join("; ", problems);
        log.warn("Overpass request failed ({})", summary);
        throw new ExternalServiceException("The map service did not answer (" + summary + ")");
    }

    /** Overpass QL for the given categories, each with its own radius. */
    static String buildQuery(double lat, double lon, Map<PlaceCategory, Integer> radii) {
        String p = String.format(Locale.ROOT, "%.6f,%.6f", lat, lon);
        StringBuilder q = new StringBuilder("[out:json][timeout:25];\n(\n");
        for (Map.Entry<PlaceCategory, Integer> e : radii.entrySet()) {
            PlaceCategory category = e.getKey();
            int radius = e.getValue();
            // metro stations are tagged like railway stations: one statement serves both kinds
            if (category == PlaceCategory.METRO && radii.containsKey(PlaceCategory.RAILWAY_STATION)) {
                continue;
            }
            if (category == PlaceCategory.RAILWAY_STATION && radii.containsKey(PlaceCategory.METRO)) {
                radius = Math.max(radius, radii.get(PlaceCategory.METRO));
            }
            for (String statement : statements(category, "(around:" + radius + "," + p + ")")) {
                q.append("  ").append(statement).append(";\n");
            }
        }
        return q.append(");\nout center 2000;").toString();
    }

    private static List<String> statements(PlaceCategory category, String around) {
        return switch (category) {
            case BUS_STOP -> List.of("node" + around + "[\"highway\"=\"bus_stop\"]",
                    "nwr" + around + "[\"amenity\"=\"bus_station\"]");
            case CAFE -> List.of("nwr" + around + "[\"amenity\"=\"cafe\"]");
            case RAILWAY_STATION, METRO -> List.of("nwr" + around + "[\"railway\"=\"station\"]");
            case AIRPORT -> List.of("nwr" + around + "[\"aeroway\"=\"aerodrome\"][\"iata\"]");
            case HOSPITAL -> List.of("nwr" + around + "[\"amenity\"=\"hospital\"]");
            case BANK -> List.of("nwr" + around + "[\"amenity\"=\"bank\"]");
            case ATM -> List.of("nwr" + around + "[\"amenity\"=\"atm\"]");
            case BUSINESS_CENTER -> List.of("nwr" + around + "[\"amenity\"=\"coworking_space\"]",
                    "nwr" + around + "[\"office\"=\"coworking\"]",
                    "nwr" + around + "[\"amenity\"=\"conference_centre\"]");
            case POLICE_STATION -> List.of("nwr" + around + "[\"amenity\"=\"police\"]");
            case HOTEL -> List.of("nwr" + around + "[\"tourism\"~\"^(hotel|guest_house)$\"]");
            case PARKING -> List.of("nwr" + around + "[\"amenity\"=\"parking\"]");
        };
    }

    /** Turns the Overpass JSON into places; a place counts only if it is inside the radius asked for its category. */
    List<RawPlace> parse(String json, double lat, double lon, Map<PlaceCategory, Integer> radii) {
        JsonNode root;
        try {
            root = mapper.readTree(json);
        } catch (IOException e) {
            throw new ExternalServiceException("unreadable answer");
        }
        JsonNode elements = root.path("elements");
        if (!elements.isArray()) {
            throw new ExternalServiceException("unexpected answer");
        }
        // Overpass answers HTTP 200 with a "remark" when it ran out of time or memory
        if (elements.isEmpty() && root.hasNonNull("remark")) {
            throw new ExternalServiceException("query failed: " + root.get("remark").asText());
        }

        List<RawPlace> places = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonNode el : elements) {
            JsonNode tags = el.path("tags");
            PlaceCategory category = classify(tags);
            Integer radius = category == null ? null : radii.get(category);
            if (radius == null) {
                continue;
            }
            JsonNode point = el.has("lat") ? el : el.path("center");   // nodes have lat/lon, ways have a center
            if (!point.has("lat") || !point.has("lon")) {
                continue;
            }
            String key = el.path("type").asText() + el.path("id").asText();
            if (!seen.add(key)) {
                continue;
            }
            double pLat = point.get("lat").asDouble();
            double pLon = point.get("lon").asDouble();
            int distance = GeoUtils.distanceMeters(lat, lon, pLat, pLon);
            if (distance > radius) {
                continue;
            }
            places.add(new RawPlace(category, displayName(tags, category), pLat, pLon, distance));
        }
        return places;
    }

    /** Keeps only the nearest few places of every category (see PlaceCategory.keep). */
    static List<RawPlace> nearestPerCategory(List<RawPlace> all) {
        Map<PlaceCategory, List<RawPlace>> grouped = new EnumMap<>(PlaceCategory.class);
        for (RawPlace p : all) {
            grouped.computeIfAbsent(p.category(), k -> new ArrayList<>()).add(p);
        }
        List<RawPlace> result = new ArrayList<>();
        for (Map.Entry<PlaceCategory, List<RawPlace>> e : grouped.entrySet()) {
            e.getValue().stream()
                    .sorted(Comparator.comparingInt(RawPlace::distanceMeters))
                    .limit(e.getKey().getKeep())
                    .forEach(result::add);
        }
        return result;
    }

    static PlaceCategory classify(JsonNode tags) {
        if ("bus_stop".equals(text(tags, "highway"))) {
            return PlaceCategory.BUS_STOP;
        }
        if ("station".equals(text(tags, "railway"))) {
            boolean metro = "subway".equals(text(tags, "station")) || "light_rail".equals(text(tags, "station"))
                    || "yes".equals(text(tags, "subway"));
            return metro ? PlaceCategory.METRO : PlaceCategory.RAILWAY_STATION;
        }
        if ("aerodrome".equals(text(tags, "aeroway"))) {
            return PlaceCategory.AIRPORT;
        }
        if ("coworking".equals(text(tags, "office"))) {
            return PlaceCategory.BUSINESS_CENTER;
        }
        String amenity = text(tags, "amenity");
        if (amenity != null) {
            switch (amenity) {
                case "bus_station":
                    return PlaceCategory.BUS_STOP;
                case "cafe":
                    return PlaceCategory.CAFE;
                case "hospital":
                    return PlaceCategory.HOSPITAL;
                case "bank":
                    return PlaceCategory.BANK;
                case "atm":
                    return PlaceCategory.ATM;
                case "coworking_space":
                case "conference_centre":
                    return PlaceCategory.BUSINESS_CENTER;
                case "police":
                    return PlaceCategory.POLICE_STATION;
                case "parking":
                    return PlaceCategory.PARKING;
                default:
                    break;
            }
        }
        String tourism = text(tags, "tourism");
        if ("hotel".equals(tourism) || "guest_house".equals(tourism)) {
            return PlaceCategory.HOTEL;
        }
        return null;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String displayName(JsonNode tags, PlaceCategory category) {
        String name = text(tags, "name:en");
        if (name == null) {
            name = text(tags, "name");
        }
        if (name == null) {
            name = text(tags, "operator");
        }
        return name == null ? "Unnamed " + category.getLabel().toLowerCase(Locale.ROOT)
                : (name.length() > 200 ? name.substring(0, 200) : name);
    }

    private static String text(JsonNode tags, String key) {
        JsonNode node = tags.get(key);
        return node == null || node.isNull() || node.asText().isBlank() ? null : node.asText();
    }
}
