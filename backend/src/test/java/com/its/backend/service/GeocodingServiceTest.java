package com.its.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.its.backend.dto.GeocodeResult;
import com.its.backend.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Parsing/formatting is tested with saved Nominatim answers, so no internet is needed. */
class GeocodingServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode json(String text) throws Exception {
        return mapper.readTree(text);
    }

    @Test
    void addressEndsWithPincodeAndDropsRepeatedParts() throws Exception {
        JsonNode node = json("""
                {"lat":"28.6315","lon":"77.2167","display_name":"Connaught Place, New Delhi, Delhi, 110001, India",
                 "address":{"road":"Connaught Place","suburb":"Connaught Place","city":"New Delhi",
                            "state_district":"New Delhi","state":"Delhi","postcode":"110001","country":"India"}}""");

        GeocodeResult r = GeocodingService.toResult(node, null, null);

        assertEquals("Connaught Place, New Delhi, Delhi - 110001", r.address());
        assertEquals("110001", r.pincode());
        assertEquals("New Delhi", r.city());
        assertEquals("Delhi", r.state());
        assertEquals(28.6315, r.latitude(), 0.00001);
        assertEquals(77.2167, r.longitude(), 0.00001);
    }

    @Test
    void houseNumberIsJoinedWithRoad() throws Exception {
        JsonNode node = json("""
                {"lat":"18.5912","lon":"73.7389","address":{"house_number":"12","road":"Rajiv Gandhi Infotech Park Road",
                 "suburb":"Hinjewadi","city":"Pune","state":"Maharashtra","postcode":"411057"}}""");

        assertEquals("12 Rajiv Gandhi Infotech Park Road, Hinjewadi, Pune, Maharashtra - 411057",
                GeocodingService.toResult(node, null, null).address());
    }

    @Test
    void usesVillageOrTownWhenThereIsNoCity() throws Exception {
        JsonNode node = json("{\"lat\":\"1\",\"lon\":\"2\",\"address\":{\"town\":\"Karjat\",\"state\":\"Maharashtra\",\"postcode\":\"410201\"}}");

        GeocodeResult r = GeocodingService.toResult(node, null, null);

        assertEquals("Karjat", r.city());
        assertEquals("Karjat, Maharashtra - 410201", r.address());
    }

    @Test
    void fallsBackToDisplayNameAndStillShowsThePincode() throws Exception {
        JsonNode node = json("{\"lat\":\"1\",\"lon\":\"2\",\"display_name\":\"Some Place, India\",\"address\":{\"postcode\":\"560001\"}}");

        GeocodeResult r = GeocodingService.toResult(node, null, null);

        assertEquals("Some Place, India - 560001", r.address());
        assertEquals("560001", r.pincode());
    }

    @Test
    void missingPincodeIsNull_andClickedPointIsUsedWhenAnswerHasNoCoordinates() throws Exception {
        JsonNode node = json("{\"address\":{\"city\":\"Pune\",\"state\":\"Maharashtra\"}}");

        GeocodeResult r = GeocodingService.toResult(node, 18.52, 73.85);

        assertNull(r.pincode());
        assertEquals("Pune, Maharashtra", r.address());
        assertEquals(18.52, r.latitude(), 0.00001);
        assertEquals(73.85, r.longitude(), 0.00001);
        assertTrue(!r.address().contains(" - "));
    }

    @Test
    void rejectsOutOfRangeCoordinatesAndTooShortSearches() {
        GeocodingService service = new GeocodingService(mapper, "http://localhost:1", "in", "test");
        assertThrows(BadRequestException.class, () -> service.reverse(91, 10));
        assertThrows(BadRequestException.class, () -> service.reverse(10, 181));
        assertThrows(BadRequestException.class, () -> service.search("ab"));
        assertThrows(BadRequestException.class, () -> service.search(null));
    }
}
