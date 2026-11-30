package com.kage.reader.core;

public final class Format {
    private Format() {}

    public static String timeAgo(long then) {
        long diff = Math.max(0, System.currentTimeMillis() - then);
        long minutes = diff / 60000L;
        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + " min ago";
        long hours = minutes / 60;
        if (hours < 24) return hours + " h ago";
        long days = hours / 24;
        if (days < 30) return days + " d ago";
        long months = days / 30;
        if (months < 12) return months + " mo ago";
        return (months / 12) + " y ago";
    }

    public static String date(long millis) {
        if (millis <= 0) return "";
        return new java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
                .format(new java.util.Date(millis));
    }
}
