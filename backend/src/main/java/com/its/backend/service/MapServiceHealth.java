package com.its.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** "Can this computer reach the map services?" - used by the Check map services button (partners/admins). */
@Component
public class MapServiceHealth {

    public record Status(String name, String url, boolean ok, long millis, String detail) {
    }

    private final String photonUrl;
    private final List<String> overpassUrls;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(6)).build();

    public MapServiceHealth(@Value("${locality.photon-url:https://photon.komoot.io}") String photonUrl,
                            @Value("${locality.overpass-urls}") String overpassUrls) {
        this.photonUrl = photonUrl.endsWith("/") ? photonUrl.substring(0, photonUrl.length() - 1) : photonUrl;
        this.overpassUrls = Arrays.stream(overpassUrls.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public List<Status> check() {
        List<Status> results = new ArrayList<>();
        results.add(probe("Photon (nearest places)", photonUrl + "/status"));
        for (String endpoint : overpassUrls) {
            String statusUrl = endpoint.replace("/api/interpreter", "/api/status");
            results.add(probe("Overpass " + URI.create(endpoint).getHost(), statusUrl));
        }
        return results;
    }

    private Status probe(String name, String url) {
        long started = System.currentTimeMillis();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "Incubify-Capstone/1.0 (student project)").GET().build();
            HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
            long millis = System.currentTimeMillis() - started;
            boolean ok = response.statusCode() == 200;
            return new Status(name, url, ok, millis, ok ? "reachable" : "HTTP " + response.statusCode());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Status(name, url, false, System.currentTimeMillis() - started, "interrupted");
        } catch (Exception e) {
            return new Status(name, url, false, System.currentTimeMillis() - started,
                    e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }
}
