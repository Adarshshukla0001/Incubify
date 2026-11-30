package com.its.backend.enums;

/** How heavily the team uses the internet. mbpsPerPerson / peoplePerAccessPoint drive the Wi-Fi estimate. */
public enum WifiUsage {
    NORMAL("Normal (email, browsing, chat)", 5, 25),
    HEAVY("Heavy (video calls, cloud tools, large files)", 10, 20),
    SERVER("Servers / hosting / CI builds / data uploads", 20, 15);

    private final String label;
    private final int mbpsPerPerson;
    private final int peoplePerAccessPoint;

    WifiUsage(String label, int mbpsPerPerson, int peoplePerAccessPoint) {
        this.label = label;
        this.mbpsPerPerson = mbpsPerPerson;
        this.peoplePerAccessPoint = peoplePerAccessPoint;
    }

    public String getLabel() {
        return label;
    }

    public int getMbpsPerPerson() {
        return mbpsPerPerson;
    }

    public int getPeoplePerAccessPoint() {
        return peoplePerAccessPoint;
    }
}
