package com.its.backend.exception;

/** An outside service (e.g. the OpenStreetMap Overpass API) failed. Mapped to HTTP 503. */
public class ExternalServiceException extends RuntimeException {
    public ExternalServiceException(String message) {
        super(message);
    }
}
