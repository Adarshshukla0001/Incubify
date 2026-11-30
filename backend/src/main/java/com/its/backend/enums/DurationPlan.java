package com.its.backend.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Billing period of a booking. The database stores the constant name (MONTHLY),
 * while the JSON API keeps the labels the frontend already uses ("Monthly", "HalfYearly"...).
 */
public enum DurationPlan {
    MONTHLY("Monthly", 1),
    QUARTERLY("Quarterly", 3),
    HALF_YEARLY("HalfYearly", 6),
    YEARLY("Yearly", 12);

    private final String label;
    private final int months;

    DurationPlan(String label, int months) {
        this.label = label;
        this.months = months;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    public int getMonths() {
        return months;
    }

    @JsonCreator
    public static DurationPlan fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        for (DurationPlan plan : values()) {
            if (plan.label.equalsIgnoreCase(v) || plan.name().equalsIgnoreCase(v)) {
                return plan;
            }
        }
        throw new IllegalArgumentException("Unknown duration: " + value);
    }
}
