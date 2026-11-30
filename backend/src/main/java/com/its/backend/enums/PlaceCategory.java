package com.its.backend.enums;

/**
 * The fixed list of places we always try to show for a center: the NEAREST one of each kind, however far away.
 * maxSearchMeters = how far we are willing to look (a bus stop 200 km away is useless, an airport is not);
 * keep = how many of the nearest places we store.
 */
public enum PlaceCategory {
    AIRPORT("Airport", 250_000, 2),
    RAILWAY_STATION("Railway station", 250_000, 2),
    METRO("Metro station", 250_000, 2),
    BUS_STOP("Bus stop / station", 30_000, 3),
    HOSPITAL("Hospital", 250_000, 3),
    BANK("Bank", 100_000, 3),
    ATM("ATM", 100_000, 3),
    BUSINESS_CENTER("Business / coworking center", 250_000, 3),
    POLICE_STATION("Police station", 100_000, 2),
    HOTEL("Hotel", 100_000, 3),
    CAFE("Cafe", 30_000, 3),
    PARKING("Parking", 30_000, 2);

    private final String label;
    private final int maxSearchMeters;
    private final int keep;

    PlaceCategory(String label, int maxSearchMeters, int keep) {
        this.label = label;
        this.maxSearchMeters = maxSearchMeters;
        this.keep = keep;
    }

    public String getLabel() {
        return label;
    }

    public int getMaxSearchMeters() {
        return maxSearchMeters;
    }

    public int getKeep() {
        return keep;
    }
}
