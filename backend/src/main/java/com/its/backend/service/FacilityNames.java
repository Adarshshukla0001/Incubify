package com.its.backend.service;

/**
 * The three facilities that also exist as yes/no flags on a center (kept so older screens keep working).
 * The facility list is the source of truth: the flags are derived from it.
 */
public final class FacilityNames {

    public static final String WIFI = "High-speed Wi-Fi";
    public static final String MEETING_ROOMS = "Meeting Rooms";
    public static final String LABS = "Labs & Prototyping";

    private FacilityNames() {
    }
}
