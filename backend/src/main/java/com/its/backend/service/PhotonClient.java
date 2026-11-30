package com.its.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.its.backend.enums.PlaceCategory;
import com.its.backend.service.OverpassClient.RawPlace;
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
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * First choice for "what is nearest?": the free Photon service (OpenStreetMap data, komoot).
 * Its /reverse endpoint answers exactly this question in ONE fast call per kind of place:
 *   /reverse?lon=..&lat=..&radius=<km>&osm_tag=amenity:hospital&limit=3     (nearest first)
 * radius may be up to 5000 km, so a hospital 80 km away is found without any widening search.
 * It is a shared demo server (fair use, no guarantee), which is fine because every center is looked up
 * only once per 30 days. Anything Photon cannot answer is handed to Overpass by NearbyPlacesFinder.
 */
@Component
public class PhotonClient {

    private static final Logger log = LoggerFactory.getLogger(PhotonClient.class);
    private static final String USER_AGENT = "Incubify-Capstone/1.0 (student project)";
    private static final int GIVE_UP_AFTER_FAILURES = 3;
    private static final Pattern AIRPORT_NAME = Pattern.compile("(?i).*(airport|aerodrome|international|domestic).*");

    /** One Photon question: which kind of place it fills, which OSM tag to filter by, how many results to ask. */
    private record Query(PlaceCategory category, String osmTag, int limit) {
    }

    // railway:station serves two categories (metro stations are tagged the same way)
    private static final List<Query> QUERIES = List.of(
            new Query(PlaceCategory.AIRPORT, "aeroway:aerodrome", 15),
            new Query(PlaceCategory.RAILWAY_STATION, "railway:station", 20),
            new Query(PlaceCategory.BUS_STOP, "highway:bus_stop", 3),
            new Query(PlaceCategory.BUS_STOP, "amenity:bus_station", 3),
            new Query(PlaceCategory.HOSPITAL, "amenity:hospital", 3),
            new Query(PlaceCategory.BANK, "amenity:bank", 3),
            new Query(PlaceCategory.ATM, "amenity:atm", 3),
            new Query(PlaceCategory.BUSINESS_CENTER, "amenity:coworking_space", 3),
            new Query(PlaceCategory.BUSINESS_CENTER, "office:coworking", 3),
            new Query(PlaceCategory.POLICE_STATION, "amenity:police", 2),
            new Query(PlaceCategory.HOTEL, "tourism:hotel", 3),
            new Query(PlaceCategory.CAFE, "amenity:cafe", 3),
            new Query(PlaceCategory.PARKING, "amenity:parking", 2));

    /** Places found, and the categories Photon really answered (an answered category with no place = "none nearby"). */
    public record Answer(List<RawPlace> places, Set<PlaceCategory> answered) {
    }

    private final ObjectMapper mapper;
    private final String baseUrl;
    private final Duration timeout;
    private final HttpClient http;

    public PhotonClient(ObjectMapper mapper,
                        @Value("${locality.photon-url:https://photon.komoot.io}") String baseUrl,
                        @Value("${locality.photon-timeout-seconds:10}") int timeoutSeconds) {
        this.mapper = mapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(6)).build();
    }

    /** Never throws: a failed question simply leaves its category out of "answered". */
    public Answer findNearest(double lat, double lon, Set<PlaceCategory> wanted) {
        List<RawPlace> places = new ArrayList<>();
        Set<PlaceCategory> answered = EnumSet.noneOf(PlaceCategory.class);
        Set<PlaceCategory> failed = EnumSet.noneOf(PlaceCategory.class);
        int consecutiveFailures = 0;

        for (Query query : QUERIES) {
            boolean needed = wanted.contains(query.category())
                    || (query.category() == PlaceCategory.RAILWAY_STATION && wanted.contains(PlaceCategory.METRO));
            if (!needed) {
                continue;
            }
            if (consecutiveFailures >= GIVE_UP_AFTER_FAILURES) {
                failed.add(query.category());                    // the service looks down: stop asking
                continue;
            }
            JsonNode features = ask(query, lat, lon);
            if (features == null) {
                consecutiveFailures++;
                failed.add(query.category());
                if (query.category() == PlaceCategory.RAILWAY_STATION) {
                    failed.add(PlaceCategory.METRO);
                }
                continue;
            }
            consecutiveFailures = 0;
            places.addAll(toPlaces(features, query.category(), lat, lon));
            answered.add(query.category());
            if (query.category() == PlaceCategory.RAILWAY_STATION) {
                answered.add(PlaceCategory.METRO);
            }
            pause(120);                                          // gentle on a free shared server
        }
        answered.removeAll(failed);                              // a kind with one failed question is not "answered"
        return new Answer(OverpassClient.nearestPerCategory(places), answered);
    }

    // ---------- HTTP ----------

    /** @return the "features" array, or null when the question could not be answered */
    private JsonNode ask(Query query, double lat, double lon) {
        int radiusKm = Math.max(1, (query.category() == PlaceCategory.RAILWAY_STATION
                ? PlaceCategory.RAILWAY_STATION : query.category()).getMaxSearchMeters() / 1000);
        String url = String.format(Locale.ROOT, "%s/reverse?lon=%.6f&lat=%.6f&radius=%d&limit=%d&osm_tag=%s",
                baseUrl, lon, lat, radiusKm, query.limit(), URLEncoder.encode(query.osmTag(), StandardCharsets.UTF_8));
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(timeout)
                    .header("User-Agent", USER_AGENT).header("Accept", "application/json").GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Photon answered HTTP {} for {}", response.statusCode(), query.osmTag());
                return null;
            }
            JsonNode features = mapper.readTree(response.body()).path("features");
            return features.isArray() ? features : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | RuntimeException e) {
            log.warn("Photon request for {} failed: {}", query.osmTag(), e.getMessage());
            return null;
        }
    }

    // ---------- JSON -> places ----------

    /** Converts Photon features into places of the given kind (the railway question yields railway AND metro). */
    List<RawPlace> toPlaces(JsonNode features, PlaceCategory asked, double lat, double lon) {
        List<RawPlace> places = new ArrayList<>();
        for (JsonNode feature : features) {
            JsonNode coords = feature.path("geometry").path("coordinates");
            if (!coords.isArray() || coords.size() < 2) {
                continue;
            }
            JsonNode props = feature.path("properties");
            PlaceCategory category = asked;
            if (asked == PlaceCategory.RAILWAY_STATION && looksLikeMetro(props)) {
                category = PlaceCategory.METRO;
            }
            if (asked == PlaceCategory.AIRPORT && !looksLikeAirport(props)) {
                continue;                                         // skip small airstrips and heliports
            }
            double pLon = coords.get(0).asDouble();               // GeoJSON order is lon, lat
            double pLat = coords.get(1).asDouble();
            int distance = GeoUtils.distanceMeters(lat, lon, pLat, pLon);
            if (distance > category.getMaxSearchMeters()) {
                continue;
            }
            places.add(new RawPlace(category, name(props, category), pLat, pLon, distance));
        }
        places.sort(Comparator.comparingInt(RawPlace::distanceMeters));
        return places;
    }

    static boolean looksLikeMetro(JsonNode props) {
        JsonNode extra = props.path("extra");
        String station = extra.path("station").asText("");
        return "subway".equals(station) || "light_rail".equals(station) || "yes".equals(extra.path("subway").asText(""))
                || props.path("name").asText("").toLowerCase(Locale.ROOT).contains("metro");
    }

    static boolean looksLikeAirport(JsonNode props) {
        return props.path("extra").has("iata") || AIRPORT_NAME.matcher(props.path("name").asText("")).matches();
    }

    private static String name(JsonNode props, PlaceCategory category) {
        String name = props.path("name").asText("").trim();
        if (name.isEmpty()) {
            return "Unnamed " + category.getLabel().toLowerCase(Locale.ROOT);
        }
        return name.length() > 200 ? name.substring(0, 200) : name;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
