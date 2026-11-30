package com.its.backend.dto;

/** Returned by every login endpoint. The frontend reads "token". */
public record AuthResponse(String token, String tokenType, long expiresInSeconds, UserDto user) {
}
