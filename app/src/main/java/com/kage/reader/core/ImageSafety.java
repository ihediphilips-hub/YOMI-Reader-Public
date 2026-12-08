package com.kage.reader.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.TreeMap;

/** Pure-Java validation shared by cover, logo and reader decoding. */
public final class ImageSafety {
    public static final int MAX_BYTES = 25 * 1024 * 1024;
    private ImageSafety() {}
    public static boolean hasUrl(String url) { return url != null && !url.trim().isEmpty(); }
    public static String tag(String url) { return url == null ? "" : url; }
    public static Map<String,String> headers(Map<String,String> headers) {
        Map<String,String> safe = new TreeMap<>();
        if (headers != null) for (Map.Entry<String,String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) safe.put(entry.getKey(), entry.getValue());
        }
        return safe;
    }
    public static int sampleSize(int width, int height, int targetWidth, long maxPixels) throws IOException {
        if (width <= 0 || height <= 0 || maxPixels <= 0) throw new IOException("Invalid image dimensions");
        int sample = 1;
        while (sample < (1 << 30)) {
            long next = (long) sample * 2;
            boolean shrinkForWidth = targetWidth > 0 && width / next >= targetWidth;
            boolean shrinkForMemory = (((long) width + sample - 1) / sample) * (((long) height + sample - 1) / sample) > maxPixels;
            if (!shrinkForWidth && !shrinkForMemory) break;
            sample *= 2;
        }
        return sample;
    }
    public static byte[] readLimited(InputStream in, int limit) throws IOException {
        if (limit <= 0) throw new IOException("Invalid image limit");
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(8192, limit));
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (read > limit - out.size()) throw new IOException("Image file is too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
