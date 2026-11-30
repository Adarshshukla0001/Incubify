package com.its.backend.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GeoUtilsTest {

    @Test
    void samePointIsZeroMetres() {
        assertEquals(0, GeoUtils.distanceMeters(28.6139, 77.2090, 28.6139, 77.2090));
    }

    @Test
    void oneHundredthOfADegreeOfLatitudeIsAboutOneKilometre() {
        // 0.009 degrees of latitude is roughly 1000 m everywhere on earth
        int d = GeoUtils.distanceMeters(28.6139, 77.2090, 28.6229, 77.2090);
        assertEquals(1000, d, 5);
    }

    @Test
    void delhiToMumbaiIsAbout1150Km() {
        int d = GeoUtils.distanceMeters(28.6139, 77.2090, 19.0760, 72.8777);
        assertEquals(1_150_000, d, 25_000);
    }

    @Test
    void distanceIsSymmetric() {
        assertEquals(GeoUtils.distanceMeters(12.97, 77.59, 13.08, 80.27),
                GeoUtils.distanceMeters(13.08, 80.27, 12.97, 77.59));
    }
}
