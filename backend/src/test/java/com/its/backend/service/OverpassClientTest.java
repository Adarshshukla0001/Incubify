package com.its.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.its.backend.enums.PlaceCategory;
import com.its.backend.exception.ExternalServiceException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the parsing and ring logic with saved sample answers, so no internet is needed. */
class OverpassClientTest {

    private static final double LAT = 28.6315;
    private static final double LON = 77.2167;

    private final ObjectMapper mapper = new ObjectMapper();
    private final OverpassClient client = new OverpassClient(mapper, "http://localhost:1/none", 5, 20);

    private static final String SAMPLE = """
            {"elements":[
              {"type":"node","id":1,"lat":28.6320,"lon":77.2170,"tags":{"amenity":"cafe","name":"Chai Point"}},
              {"type":"node","id":2,"lat":28.6330,"lon":77.2180,"tags":{"highway":"bus_stop","name":"CP Bus Stop"}},
              {"type":"way","id":3,"center":{"lat":28.6400,"lon":77.2200},"tags":{"amenity":"hospital","name":"City Hospital"}},
              {"type":"node","id":4,"lat":28.6315,"lon":77.2167,"tags":{"railway":"station","station":"subway","name":"Rajiv Chowk"}},
              {"type":"node","id":5,"lat":28.6320,"lon":77.2170,"tags":{"shop":"bakery","name":"Not a category"}},
              {"type":"node","id":1,"lat":28.6320,"lon":77.2170,"tags":{"amenity":"cafe","name":"Duplicate of id 1"}},
              {"type":"node","id":6,"lat":28.6320,"lon":77.2170,"tags":{"amenity":"atm"}},
              {"type":"node","id":7,"lat":28.6322,"lon":77.2172,"tags":{"amenity":"bank","name":"State Bank"}},
              {"type":"node","id":8,"lat":28.6325,"lon":77.2175,"tags":{"amenity":"coworking_space","name":"WeWork CP"}}
            ]}""";

    private JsonNode tags(String json) throws Exception {
        return mapper.readTree(json);
    }

    @Test
    void parsesNodesAndWays_dropsUnknownKinds_andDuplicates() {
        List<OverpassClient.RawPlace> places = client.parse(SAMPLE, LAT, LON, OverpassClient.allWithin(5000));

        assertEquals(7, places.size());   // cafe, bus stop, hospital, metro, atm, bank, coworking
        OverpassClient.RawPlace cafe = places.stream().filter(p -> p.category() == PlaceCategory.CAFE).findFirst().orElseThrow();
        assertEquals("Chai Point", cafe.name());                // first one wins, duplicate ignored
        assertTrue(cafe.distanceMeters() > 0 && cafe.distanceMeters() < 150);
    }

    @Test
    void banksAndAtmsAreSeparateKinds_andCoworkingIsABusinessCenter() {
        List<OverpassClient.RawPlace> places = client.parse(SAMPLE, LAT, LON, OverpassClient.allWithin(5000));

        assertEquals("State Bank", places.stream().filter(p -> p.category() == PlaceCategory.BANK).findFirst().orElseThrow().name());
        assertEquals("Unnamed atm", places.stream().filter(p -> p.category() == PlaceCategory.ATM).findFirst().orElseThrow().name());
        assertEquals("WeWork CP", places.stream().filter(p -> p.category() == PlaceCategory.BUSINESS_CENTER).findFirst().orElseThrow().name());
    }

    @Test
    void wayUsesItsCenterPoint_andMetroIsRecognised() {
        List<OverpassClient.RawPlace> places = client.parse(SAMPLE, LAT, LON, OverpassClient.allWithin(5000));

        OverpassClient.RawPlace hospital = places.stream().filter(p -> p.category() == PlaceCategory.HOSPITAL).findFirst().orElseThrow();
        assertTrue(hospital.distanceMeters() > 800 && hospital.distanceMeters() < 1300);

        OverpassClient.RawPlace metro = places.stream().filter(p -> p.category() == PlaceCategory.METRO).findFirst().orElseThrow();
        assertEquals(0, metro.distanceMeters());
        assertEquals("Rajiv Chowk", metro.name());
    }

    @Test
    void onlyKindsAskedForInThisRingAreKept_andOnlyInsideTheirRadius() {
        Map<PlaceCategory, Integer> radii = new EnumMap<>(PlaceCategory.class);
        radii.put(PlaceCategory.CAFE, 800);
        radii.put(PlaceCategory.HOSPITAL, 500);                 // the sample hospital is about 1 km away

        List<OverpassClient.RawPlace> places = client.parse(SAMPLE, LAT, LON, radii);

        assertEquals(1, places.size());
        assertEquals(PlaceCategory.CAFE, places.get(0).category());
    }

    @Test
    void overpassTimeoutRemarkIsTreatedAsFailure() {
        String timedOut = "{\"elements\":[],\"remark\":\"runtime error: Query timed out\"}";
        assertThrows(ExternalServiceException.class, () -> client.parse(timedOut, LAT, LON, OverpassClient.allWithin(1000)));
    }

    @Test
    void garbageAnswerIsTreatedAsFailure() {
        assertThrows(ExternalServiceException.class, () -> client.parse("<html>busy</html>", LAT, LON, OverpassClient.allWithin(1000)));
        assertThrows(ExternalServiceException.class, () -> client.parse("{\"hello\":1}", LAT, LON, OverpassClient.allWithin(1000)));
    }

    @Test
    void keepsOnlyTheNearestFewPerCategory() {
        List<OverpassClient.RawPlace> many = new ArrayList<>();
        for (int i = 8; i >= 1; i--) {
            many.add(new OverpassClient.RawPlace(PlaceCategory.BUS_STOP, "Stop " + i, LAT, LON, i * 100));
        }
        List<OverpassClient.RawPlace> kept = OverpassClient.nearestPerCategory(many);

        assertEquals(PlaceCategory.BUS_STOP.getKeep(), kept.size());
        assertEquals(100, kept.stream().mapToInt(OverpassClient.RawPlace::distanceMeters).min().orElse(-1));
        assertEquals(PlaceCategory.BUS_STOP.getKeep() * 100,
                kept.stream().mapToInt(OverpassClient.RawPlace::distanceMeters).max().orElse(-1));
    }

    // ---------- the widening rings ----------

    @Test
    void firstRingAsksForEverythingWithinOneKilometre() {
        Map<PlaceCategory, Integer> radii = OverpassClient.radiiFor(EnumSet.allOf(PlaceCategory.class), 1_000, new EnumMap<>(PlaceCategory.class));

        assertEquals(PlaceCategory.values().length, radii.size());
        assertTrue(radii.values().stream().allMatch(r -> r == 1_000));
    }

    @Test
    void laterRingsAskOnlyForWhatIsStillMissing_andNeverBeyondTheKindsOwnLimit() {
        Map<PlaceCategory, Integer> searched = new EnumMap<>(PlaceCategory.class);
        searched.put(PlaceCategory.BUS_STOP, 30_000);           // bus stops are only searched up to 30 km
        searched.put(PlaceCategory.AIRPORT, 30_000);

        Map<PlaceCategory, Integer> radii = OverpassClient.radiiFor(
                EnumSet.of(PlaceCategory.BUS_STOP, PlaceCategory.AIRPORT), 100_000, searched);

        assertNull(radii.get(PlaceCategory.BUS_STOP));          // already searched as far as allowed
        assertEquals(100_000, radii.get(PlaceCategory.AIRPORT));// airports are searched further
    }

    @Test
    void nothingIsAskedOnceEveryKindIsFound() {
        assertTrue(OverpassClient.radiiFor(EnumSet.noneOf(PlaceCategory.class), 10_000, new EnumMap<>(PlaceCategory.class)).isEmpty());
    }

    // ---------- the query text ----------

    @Test
    void queryUsesDotsForDecimals_andEachRadius() {
        Map<PlaceCategory, Integer> radii = new EnumMap<>(PlaceCategory.class);
        radii.put(PlaceCategory.HOSPITAL, 30_000);
        radii.put(PlaceCategory.ATM, 3_000);

        String query = OverpassClient.buildQuery(28.6315, 77.2167, radii);

        assertTrue(query.contains("28.631500,77.216700"));              // dot, never a decimal comma
        assertTrue(query.contains("around:30000") && query.contains("hospital"));
        assertTrue(query.contains("around:3000") && query.contains("\"atm\""));
        assertTrue(!query.contains("cafe"));                            // kinds not asked for are not in the query
        assertTrue(query.endsWith("out center 2000;"));
    }

    @Test
    void metroAndRailwayShareOneStatement_andBusStationsAndCoworkingAreSearched() {
        String query = OverpassClient.buildQuery(28.6315, 77.2167, OverpassClient.allWithin(5000));

        assertEquals(1, query.split("\"railway\"=\"station\"", -1).length - 1);
        assertTrue(query.contains("bus_station") && query.contains("coworking_space") && query.contains("police"));
        assertTrue(query.contains("aerodrome"));
    }

    // ---------- classification ----------

    @Test
    void classifiesTheFixedKinds() throws Exception {
        assertEquals(PlaceCategory.BANK, OverpassClient.classify(tags("{\"amenity\":\"bank\"}")));
        assertEquals(PlaceCategory.ATM, OverpassClient.classify(tags("{\"amenity\":\"atm\"}")));
        assertEquals(PlaceCategory.POLICE_STATION, OverpassClient.classify(tags("{\"amenity\":\"police\"}")));
        assertEquals(PlaceCategory.BUS_STOP, OverpassClient.classify(tags("{\"amenity\":\"bus_station\"}")));
        assertEquals(PlaceCategory.BUSINESS_CENTER, OverpassClient.classify(tags("{\"office\":\"coworking\"}")));
        assertEquals(PlaceCategory.BUSINESS_CENTER, OverpassClient.classify(tags("{\"amenity\":\"conference_centre\"}")));
        assertEquals(PlaceCategory.AIRPORT, OverpassClient.classify(tags("{\"aeroway\":\"aerodrome\"}")));
        assertEquals(PlaceCategory.RAILWAY_STATION, OverpassClient.classify(tags("{\"railway\":\"station\"}")));
        assertEquals(PlaceCategory.METRO, OverpassClient.classify(tags("{\"railway\":\"station\",\"station\":\"subway\"}")));
        assertNull(OverpassClient.classify(mapper.createObjectNode()));
    }
}
