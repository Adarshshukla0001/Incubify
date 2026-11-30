package com.its.backend.dto;

/** One address found on the map (by clicking a point, or by searching for text). */
public record GeocodeResult(String address, String pincode, String city, String state,
                            double latitude, double longitude) {
}
