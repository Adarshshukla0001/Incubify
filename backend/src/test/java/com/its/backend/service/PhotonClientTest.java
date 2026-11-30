package com.its.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.its.backend.enums.PlaceCategory;
import com.its.backend.service.OverpassClient.RawPlace;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Parsing is tested with saved Photon answers (GeoJSON, coordinates are [lon, lat]), so no internet is needed. */
class PhotonClientTest {

    private static final double LAT = 28.6315;
    private static final double LON = 77.2167;

    private final ObjectMapper mapper = new ObjectMapper();
    private final PhotonClient client = new PhotonClient(mapper, "http://localhost:1", 2);

    private JsonNode features(String json) throws Exception {
        return mapper.readTree(json).path("features");
    }

    @Test
    void placesAreConvertedToDistancesAndSortedNearestFirst() throws Exception {
        JsonNode f = features("""
                {"features":[
                  {"type":"Feature","geometry":{"type":"Point","coordinates":[77.2200,28.6400]},"properties":{"name":"Far Hospital"}},
                  {"type":"Feature","geometry":{"type":"Point","coordinates":[77.2170,28.6320]},"properties":{"name":"Near Hospital"}}
                ]}""");

        List<RawPlace> places = client.toPlaces(f, PlaceCategory.HOSPITAL, LAT, LON);

        assertEquals(2, places.size());
        assertEquals("Near Hospital", places.get(0).name());
        assertTrue(places.get(0).distanceMeters() < places.get(1).distanceMeters());
        assertEquals(28.6320, places.get(0).latitude(), 0.00001);       // lat/lon were not swapped
        assertEquals(77.2170, places.get(0).longitude(), 0.00001);
        assertEquals(PlaceCategory.HOSPITAL, places.get(0).category());
    }

    @Test
    void railwayAnswersAreSplitIntoMetroAndRailway() throws Exception {
        JsonNode f = features("""
                {"features":[
                  {"geometry":{"coordinates":[77.2167,28.6315]},"properties":{"name":"Rajiv Chowk Metro Station"}},
                  {"geometry":{"coordinates":[77.2200,28.6400]},"properties":{"name":"Some Halt","extra":{"station":"subway"}}},
                  {"geometry":{"coordinates":[77.2190,28.6420]},"properties":{"name":"New Delhi Railway Station"}}
                ]}""");

        List<RawPlace> places = client.toPlaces(f, PlaceCategory.RAILWAY_STATION, LAT, LON);

        assertEquals(2, places.stream().filter(p -> p.category() == PlaceCategory.METRO).count());
        assertEquals(1, places.stream().filter(p -> p.category() == PlaceCategory.RAILWAY_STATION).count());
        assertEquals("New Delhi Railway Station",
                places.stream().filter(p -> p.category() == PlaceCategory.RAILWAY_STATION).findFirst().orElseThrow().name());
    }

    @Test
    void smallAirstripsAreSkippedButRealAirportsAreKept() throws Exception {
        JsonNode f = features("""
                {"features":[
                  {"geometry":{"coordinates":[77.1000,28.5562]},"properties":{"name":"Indira Gandhi International Airport"}},
                  {"geometry":{"coordinates":[77.2000,28.6000]},"properties":{"name":"Farm Airstrip"}},
                  {"geometry":{"coordinates":[77.3000,28.7000]},"properties":{"name":"Hindon","extra":{"iata":"HDO"}}}
                ]}""");

        List<RawPlace> places = client.toPlaces(f, PlaceCategory.AIRPORT, LAT, LON);

        assertEquals(2, places.size());
        assertTrue(places.stream().noneMatch(p -> p.name().equals("Farm Airstrip")));
    }

    @Test
    void placesBeyondTheKindsMaximumDistanceAreDropped() throws Exception {
        // a cafe about 100 km away is beyond the 30 km limit for cafes
        JsonNode f = features("{\"features\":[{\"geometry\":{\"coordinates\":[77.2167,29.5300]},\"properties\":{\"name\":\"Far cafe\"}}]}");
        assertTrue(client.toPlaces(f, PlaceCategory.CAFE, LAT, LON).isEmpty());
    }

    @Test
    void unnamedPlacesGetAReadableName_andBrokenFeaturesAreIgnored() throws Exception {
        JsonNode f = features("""
                {"features":[
                  {"geometry":{"coordinates":[77.2170,28.6320]},"properties":{}},
                  {"geometry":{"coordinates":[]},"properties":{"name":"No position"}},
                  {"properties":{"name":"No geometry"}}
                ]}""");

        List<RawPlace> places = client.toPlaces(f, PlaceCategory.ATM, LAT, LON);

        assertEquals(1, places.size());
        assertEquals("Unnamed atm", places.get(0).name());
    }

    @Test
    void metroAndAirportDetectionHelpers() throws Exception {
        assertTrue(PhotonClient.looksLikeMetro(mapper.readTree("{\"name\":\"Hauz Khas Metro\"}")));
        assertTrue(PhotonClient.looksLikeMetro(mapper.readTree("{\"extra\":{\"subway\":\"yes\"}}")));
        assertFalse(PhotonClient.looksLikeMetro(mapper.readTree("{\"name\":\"Pune Junction\"}")));
        assertTrue(PhotonClient.looksLikeAirport(mapper.readTree("{\"name\":\"Pune Airport\"}")));
        assertFalse(PhotonClient.looksLikeAirport(mapper.readTree("{\"name\":\"Heli pad\"}")));
    }

    @Test
    void anUnreachableServerAnswersNothingButNeverThrows() {
        PhotonClient.Answer answer = client.findNearest(LAT, LON, Set.of(PlaceCategory.CAFE));

        assertTrue(answer.places().isEmpty());
        assertTrue(answer.answered().isEmpty());          // nothing was answered, so Overpass will be asked
    }
}
