package com.kage.reader.sources.repo;

/** Dotted numeric version comparison ("1.2.10" is newer than "1.2.9"). */
public final class Versions {
    private Versions() {}

    public static boolean valid(String v) {
        return v != null && v.matches("\\d{1,6}(\\.\\d{1,6}){0,3}");
    }

    public static int compare(String a, String b) {
        String[] pa = a == null ? new String[0] : a.split("\\.");
        String[] pb = b == null ? new String[0] : b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            long x = i < pa.length ? parse(pa[i]) : 0;
            long y = i < pb.length ? parse(pb[i]) : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    private static long parse(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
