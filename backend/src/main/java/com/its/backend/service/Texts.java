package com.its.backend.service;

import java.util.List;
import java.util.Locale;

/** Tiny helpers for cleaning user input. */
public final class Texts {

    private Texts() {
    }

    /** Trims; returns null for null/blank so empty form fields are stored as NULL. */
    public static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static List<String> cleanList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream().map(Texts::clean).filter(v -> v != null).toList();
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
