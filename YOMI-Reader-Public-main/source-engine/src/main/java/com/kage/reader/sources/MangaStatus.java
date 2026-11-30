package com.kage.reader.sources;

public enum MangaStatus {
    UNKNOWN, ONGOING, COMPLETED, HIATUS, CANCELLED;

    public String label() {
        switch (this) {
            case ONGOING: return "Ongoing";
            case COMPLETED: return "Completed";
            case HIATUS: return "On hiatus";
            case CANCELLED: return "Cancelled";
            default: return "Unknown";
        }
    }

    public static MangaStatus parse(String value) {
        if (value == null) return UNKNOWN;
        try {
            return valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return UNKNOWN;
        }
    }
}
