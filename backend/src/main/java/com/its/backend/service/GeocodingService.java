package com.its.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.its.backend.dto.GeocodeResult;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ExternalServiceException;
import com.its.backend.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Address <-> map position, using OpenStreetMap's free Nominatim service.
 *  - reverse: a clicked point -> a full address with PIN code;
 *  - search:  typed address text -> map positions.
 * Nominatim's usage policy allows at most 1 request per second and requires an identifying User-Agent,
 * so every call goes through this server (one throttle for all users) and answers are cached.
 */
@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);
    private static final long MIN_GAP_MILLIS = 1100;

    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String countryCodes;
    private final String userAgent;
    private final HttpClient http;

    private final Object throttle = new Object();
    private long lastCallMillis = 0;

    /** Small LRU cache: the same click or search is not asked twice. */
    private final Map<String, List<GeocodeResult>> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<GeocodeResult>> eldest) {
                    return size() > 500;
                }
            });

    public GeocodingService(ObjectMapper mapper,
                            @Value("${geocode.nominatim-url:https://nominatim.openstreetmap.org}") String baseUrl,
                            @Value("${geocode.country-codes:in}") String countryCodes,
                            @Value("${geocode.user-agent:Incubify-Capstone/1.0 (student project)}") String userAgent) {
        this.mapper = mapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.countryCodes = countryCodes;
        this.userAgent = userAgent;
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(8)).build();
    }

    /** Address (with PIN code) of a point on the map. */
    public GeocodeResult reverse(double lat, double lon) {
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            throw new BadRequestException("Latitude or longitude is out of range");
        }
        String key = String.format(Locale.ROOT, "r:%.5f,%.5f", lat, lon);
        List<GeocodeResult> cached = cache.get(key);
        if (cached != null) {
            return cached.get(0);
        }
        JsonNode node = get(String.format(Locale.ROOT,
                "/reverse?format=jsonv2&addressdetails=1&zoom=18&lat=%.6f&lon=%.6f", lat, lon));
        if (node.has("error")) {
            throw new ResourceNotFoundException("No address was found at this spot. Try a nearby point or type the address.");
        }
        GeocodeResult result = toResult(node, lat, lon);
        cache.put(key, List.of(result));
        return result;
    }

    /** Up to 5 map positions for typed address text (best match first). */
    public List<GeocodeResult> search(String query) {
        String q = query == null ? "" : query.trim().replaceAll("\\s+", " ");
        if (q.length() < 4 || q.length() > 200) {
            throw new BadRequestException("Address text must be between 4 and 200 characters");
        }
        String key = "s:" + q.toLowerCase(Locale.ROOT);
        List<GeocodeResult> cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        JsonNode array = get("/search?format=jsonv2&addressdetails=1&limit=5"
                + (countryCodes == null || countryCodes.isBlank() ? "" : "&countrycodes=" + countryCodes)
                + "&q=" + URLEncoder.encode(q, StandardCharsets.UTF_8));
        List<GeocodeResult> results = new ArrayList<>();
        if (array.isArray()) {
            for (JsonNode node : array) {
                if (node.has("lat") && node.has("lon")) {
                    results.add(toResult(node, null, null));
                }
            }
        }
        cache.put(key, results);
        return results;
    }

    // ---------- HTTP ----------

    private JsonNode get(String pathAndQuery) {
        waitForTurn();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + pathAndQuery))
                    .timeout(Duration.ofSeconds(12))
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "en")
                    .GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Nominatim answered HTTP {}", response.statusCode());
                throw new ExternalServiceException("The address lookup service answered HTTP " + response.statusCode()
                        + ". You can still type the address and set the pin on the map yourself.");
            }
            return mapper.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExternalServiceException("Address lookup was interrupted");
        } catch (IOException e) {
            log.warn("Nominatim request failed: {}", e.getMessage());
            throw new ExternalServiceException("The address lookup service could not be reached. "
                    + "You can still type the address and set the pin on the map yourself.");
        }
    }

    /** One outgoing request at a time, at least 1.1 s apart (Nominatim's rule), shared by all users. */
    private void waitForTurn() {
        synchronized (throttle) {
            long wait = lastCallMillis + MIN_GAP_MILLIS - System.currentTimeMillis();
            if (wait > 0) {
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            lastCallMillis = System.currentTimeMillis();
        }
    }

    // ---------- JSON -> result ----------

    static GeocodeResult toResult(JsonNode node, Double fallbackLat, Double fallbackLon) {
        double lat = node.has("lat") ? node.get("lat").asDouble() : fallbackLat;
        double lon = node.has("lon") ? node.get("lon").asDouble() : fallbackLon;
        JsonNode address = node.path("address");

        String pincode = text(address, "postcode");
        String city = first(address, "city", "town", "village", "municipality", "county", "state_district");
        String state = text(address, "state");
        return new GeocodeResult(formatAddress(address, text(node, "display_name"), pincode), pincode, city, state, lat, lon);
    }

    /** "Road, Area, City, State - 110001" (Indian style, PIN code at the end). */
    static String formatAddress(JsonNode address, String displayName, String pincode) {
        Set<String> parts = new LinkedHashSet<>();
        String line1 = join(" ", text(address, "house_number"), text(address, "road"));
        addDistinct(parts, line1);
        addDistinct(parts, first(address, "suburb", "neighbourhood", "quarter", "city_district"));
        addDistinct(parts, first(address, "city", "town", "village", "municipality", "county"));
        addDistinct(parts, text(address, "state_district"));
        addDistinct(parts, text(address, "state"));

        String result;
        if (parts.isEmpty()) {
            result = displayName == null ? "" : displayName;
            if (pincode != null && !result.contains(pincode)) {
                result = result + (result.isEmpty() ? "" : " - ") + pincode;
            }
            return result;
        }
        result = String.join(", ", parts);
        return pincode == null ? result : result + " - " + pincode;
    }

    private static void addDistinct(Set<String> parts, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        boolean already = parts.stream().anyMatch(p -> p.equalsIgnoreCase(value));
        if (!already) {
            parts.add(value);
        }
    }

    private static String join(String glue, String... values) {
        List<String> present = new ArrayList<>();
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                present.add(v);
            }
        }
        return present.isEmpty() ? null : String.join(glue, present);
    }

    private static String first(JsonNode node, String... keys) {
        for (String key : keys) {
            String value = text(node, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String text(JsonNode node, String key) {
        JsonNode value = node.get(key);
        return value == null || value.isNull() || value.asText().isBlank() ? null : value.asText().trim();
    }
}
