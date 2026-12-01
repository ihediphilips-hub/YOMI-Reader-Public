package com.kage.reader.sources;

import java.util.ArrayList;
import java.util.List;

/** Source-provided details. Fields the source does not provide stay null/empty. */
public final class MangaDetails {
    public String title;
    public final List<String> alternateTitles = new ArrayList<>();
    public String coverUrl;
    public String description;
    public String releaseInformation;
    public String author;
    public String artist;
    public final List<String> genres = new ArrayList<>();
    public MangaStatus status = MangaStatus.UNKNOWN;
    /** The source's own rating, normalised to 0..1; negative when the source does not publish one. */
    public float rating = -1f;
}
